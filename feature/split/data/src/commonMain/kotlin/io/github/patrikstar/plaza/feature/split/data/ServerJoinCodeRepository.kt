package io.github.patrikstar.plaza.feature.split.data

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.map
import io.github.patrikstar.plaza.feature.split.contract.JoinGroupRequest
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.JoinCode
import io.github.patrikstar.plaza.feature.split.domain.JoinCodeRepository
import io.github.patrikstar.plaza.feature.split.domain.JoinOffer
import io.github.patrikstar.plaza.feature.split.domain.MemberId

internal class ServerJoinCodeRepository(
    private val server: SplitServer,
    private val requests: SyncedRequests,
) : JoinCodeRepository {

    override suspend fun create(groupId: GroupId): Outcome<JoinCode> =
        requests.send { server.createCode(groupId.value) }.map(::JoinCode)

    override suspend fun turnOff(groupId: GroupId): Outcome<Unit> = server.turnCodesOff(groupId.value)

    override suspend fun open(code: JoinCode): Outcome<JoinOffer> = server.openCode(code.value).map { it.toDomain() }

    override suspend fun join(code: JoinCode, name: MemberId?): Outcome<GroupId> =
        requests.send { server.join(JoinGroupRequest(code.value, name?.value)) }.map(::GroupId)
}
