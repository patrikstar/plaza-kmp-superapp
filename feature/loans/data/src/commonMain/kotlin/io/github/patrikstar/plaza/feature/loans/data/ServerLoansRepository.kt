package io.github.patrikstar.plaza.feature.loans.data

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.common.outcome.outcomeOf
import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.core.network.followServer
import io.github.patrikstar.plaza.feature.loans.api.LoanId
import io.github.patrikstar.plaza.feature.loans.api.MyLoans
import io.github.patrikstar.plaza.feature.loans.database.LoansDao
import io.github.patrikstar.plaza.feature.loans.domain.LoanDraft
import io.github.patrikstar.plaza.feature.loans.domain.LoanTerms
import io.github.patrikstar.plaza.feature.loans.domain.LoansErrorCodes
import io.github.patrikstar.plaza.feature.loans.domain.LoansRepository
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Room has everything the server has, and [run] keeps it so (ADR-055). A change goes to the server first. */
internal class ServerLoansRepository(
    private val server: LoansServer,
    private val dao: LoansDao,
    private val transactions: DatabaseTransactions,
    private val currentUser: CurrentUser,
) : LoansRepository {

    /** One at a time, or an older answer could replace a newer one. */
    private val refreshing = Mutex()

    /** Follows the signed-in user's loans. Never returns. */
    suspend fun run(): Nothing = followServer(server::listen, beforeListening = ::refreshTerms, refresh = ::refresh)

    override fun observeLoans(): Flow<MyLoans> = flow {
        val isKnown = dao.hasApplications()
        if (!isKnown) refresh().getOrThrow()
        // What is known shows at once, and the server's answer replaces it.
        emitAll(merge(observeKnown(), flow { if (isKnown) refresh() }))
    }

    /** Loans and applications are saved together, but read apart: a loan can be here a moment before its application's answer. */
    override fun observeKnown(): Flow<MyLoans> =
        combine(dao.observeLoans(), dao.observeApplications()) { loans, applications ->
            MyLoans(loans.map { it.toDomain() }, applications.mapNotNull { it.toDomain() })
        }.distinctUntilChanged()

    override fun observeTerms(): Flow<List<LoanTerms>> = flow {
        if (dao.observeTerms().first().isEmpty()) refreshTerms().getOrThrow()
        emitAll(dao.observeTerms())
    }.distinctUntilChanged().map { terms -> terms.map { it.toDomain() } }

    override suspend fun apply(id: LoanId, draft: LoanDraft): Outcome<Unit> =
        change { server.apply(id.value, draft.toApi()) }

    override suspend fun acceptOffer(id: LoanId): Outcome<Unit> = change { server.acceptOffer(id.value) }

    override suspend fun declineOffer(id: LoanId): Outcome<Unit> = change { server.declineOffer(id.value) }

    override suspend fun payDue(id: LoanId): Outcome<Unit> = change { server.payDue(id.value) }

    override suspend fun repay(id: LoanId, payoff: Money): Outcome<Unit> =
        change { server.repay(id.value, payoff.amountMinor) }

    /**
     * When only the refresh fails the change is still made, and the server's signal brings it later. Some refusals mean that what
     * is here is out of date.
     */
    private suspend fun change(request: suspend () -> Outcome<Unit>): Outcome<Unit> {
        val outcome = request()
        if (outcome !is Outcome.Failure || outcome.error.code in OUT_OF_DATE) refresh()
        return outcome
    }

    override suspend fun refresh(): Outcome<Unit> = refreshing.withLock {
        outcomeOf {
            val userId = currentUser.id.first() ?: return@outcomeOf
            val mine = server.loans().getOrThrow()
            saveFor(userId) {
                dao.deleteLoans()
                dao.saveLoans(mine.loans.map { it.toEntity() })
                dao.savePayments(mine.loans.flatMap { it.paymentEntities() })
                dao.deleteApplications()
                dao.saveApplications(mine.applications.map { it.toEntity() })
            }
        }
    }

    private suspend fun refreshTerms(): Outcome<Unit> = outcomeOf {
        val userId = currentUser.id.first() ?: return@outcomeOf
        val terms = server.terms().getOrThrow().terms.mapIndexed { index, term -> term.toEntity(position = index) }
        saveFor(userId) {
            dao.deleteTerms()
            dao.saveTerms(terms)
        }
    }

    /** Not after a sign-out: nothing of the user's session stays on the device (ADR-034). */
    private suspend fun saveFor(userId: String, save: suspend () -> Unit) = transactions.write {
        if (currentUser.id.first() == userId) save()
    }

    private companion object {
        /** After [LoansErrorCodes.NOT_ENOUGH_MONEY] some of the due payments may be made. */
        val OUT_OF_DATE = setOf(
            LoansErrorCodes.ALREADY_OPEN,
            LoansErrorCodes.OFFER_GONE,
            LoansErrorCodes.NOT_ENOUGH_MONEY,
            LoansErrorCodes.AMOUNT_CHANGED,
        )
    }
}
