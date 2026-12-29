package io.github.patrikstar.plaza.feature.split.presentation.testing

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.JoinCode
import io.github.patrikstar.plaza.feature.split.domain.JoinCodeRepository
import io.github.patrikstar.plaza.feature.split.domain.JoinOffer
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.SplitErrorCodes

internal class FakeJoinCodeRepository : JoinCodeRepository {
    /** What every code leads to; `null`: it has ended. */
    var offer: JoinOffer? = null

    /** Every call that got through, in order: "join secret as anna". */
    val calls = mutableListOf<String>()

    /** While set, every call fails. */
    var error: AppError? = null

    /** While set, only joining fails. */
    var joinError: AppError? = null

    override suspend fun create(groupId: GroupId): Outcome<JoinCode> =
        call("create ${groupId.value}") { JoinCode("code-${calls.size}") }

    override suspend fun turnOff(groupId: GroupId): Outcome<Unit> = call("turn off ${groupId.value}") { }

    override suspend fun open(code: JoinCode): Outcome<JoinOffer> {
        error?.let { return Outcome.Failure(it) }
        return offer?.let { Outcome.Success(it) } ?: Outcome.Failure(AppError(SplitErrorCodes.CODE_ENDED))
    }

    override suspend fun join(code: JoinCode, name: MemberId?): Outcome<GroupId> {
        joinError?.let { return Outcome.Failure(it) }
        return call("join ${code.value} as ${name?.value}") { GroupId("trip") }
    }

    private fun <T> call(what: String, value: () -> T): Outcome<T> {
        error?.let { return Outcome.Failure(it) }
        calls += what
        return Outcome.Success(value())
    }
}
