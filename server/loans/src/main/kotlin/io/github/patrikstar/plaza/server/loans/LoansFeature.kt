package io.github.patrikstar.plaza.server.loans

import io.github.patrikstar.plaza.server.common.ExchangeRates
import io.github.patrikstar.plaza.server.common.Ledger
import io.github.patrikstar.plaza.server.common.LiveConnections
import io.github.patrikstar.plaza.server.common.OpenLoans
import io.github.patrikstar.plaza.server.common.VerifiedIdentities
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopping
import io.ktor.server.routing.routing
import java.time.Clock
import kotlinx.coroutines.launch
import org.jetbrains.exposed.v1.jdbc.Database
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.ktor.ext.get
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

/**
 * Needs a [Database] and [LiveConnections] from the assembler, a [Clock] from `server:auth`, the [Ledger] from `server:accounts`,
 * [VerifiedIdentities] from `server:kyc` and [ExchangeRates] from `server:transfers`. Whoever closes an account or deletes a profile
 * gets [OpenLoans] from here.
 */
val loansModule: Module = module {
    single<LoansStore> { create(::loansStore) }
    single<LoanChanges>()
    single<LoanApplications>()
    single<LoanPayments>()
    single<LoansOverview>()
    single<LoansNotPaidBack>() bind OpenLoans::class
}

/** The routes of loans, the answers to applications and the monthly payments. */
fun Application.loansFeature() {
    val overview = get<LoansOverview>()
    val applications = get<LoanApplications>()
    val payments = get<LoanPayments>()
    routing { loansRoutes(overview, applications, payments) }
    val work = launch {
        launch { answerApplications(applications) }
        launch { takeLoanPayments(payments) }
    }
    // Before Koin closes the database.
    monitor.subscribe(ApplicationStopping) { work.cancel() }
}

private fun loansStore(database: Database) = LoansStore(database)
