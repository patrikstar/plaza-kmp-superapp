package io.github.patrikstar.plaza.server.app

import io.github.patrikstar.plaza.feature.profile.contract.DeleteProfileRequest
import io.github.patrikstar.plaza.feature.split.contract.ExpenseRequest
import io.github.patrikstar.plaza.feature.split.contract.ExpenseResponse
import io.github.patrikstar.plaza.feature.split.contract.FreeNameResponse
import io.github.patrikstar.plaza.feature.split.contract.GroupChangesResponse
import io.github.patrikstar.plaza.feature.split.contract.GroupRequest
import io.github.patrikstar.plaza.feature.split.contract.GroupVersionResponse
import io.github.patrikstar.plaza.feature.split.contract.GroupsResponse
import io.github.patrikstar.plaza.feature.split.contract.InvitationRequest
import io.github.patrikstar.plaza.feature.split.contract.InvitationResponse
import io.github.patrikstar.plaza.feature.split.contract.InvitationsResponse
import io.github.patrikstar.plaza.feature.split.contract.JoinCodeRequest
import io.github.patrikstar.plaza.feature.split.contract.JoinCodeResponse
import io.github.patrikstar.plaza.feature.split.contract.JoinGroupRequest
import io.github.patrikstar.plaza.feature.split.contract.JoinedGroupResponse
import io.github.patrikstar.plaza.feature.split.contract.MemberRequest
import io.github.patrikstar.plaza.feature.split.contract.MemberResponse
import io.github.patrikstar.plaza.feature.split.contract.NewJoinCodeResponse
import io.github.patrikstar.plaza.feature.split.contract.ParticipantDto
import io.github.patrikstar.plaza.feature.split.contract.SettlementRequest
import io.github.patrikstar.plaza.feature.split.contract.SplitApiErrorCodes
import io.github.patrikstar.plaza.feature.split.contract.SplitDto
import io.github.patrikstar.plaza.feature.split.contract.SplitKinds
import io.github.patrikstar.plaza.feature.split.contract.SplitRules
import io.github.patrikstar.plaza.feature.split.contract.SplitSignal
import io.github.patrikstar.plaza.shared.contract.ApiErrorCodes
import io.github.patrikstar.plaza.shared.contract.ValidationCodes
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import io.ktor.websocket.close
import java.sql.DriverManager
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.testcontainers.postgresql.PostgreSQLContainer

/**
 * Groups on the real server and PostgreSQL (ADR-053). Needs Docker. There is no invitation yet, so a second account gets into
 * a group through the database.
 */
class SplitServerTest {

    @Test
    fun aGroupIsMadeOnceAndOnlyItsMembersSeeIt() = split { olena, taras ->
        val trip = olena.newGroup("  Lviv ")
        olena.makeGroup(trip, "Lviv").expect(HttpStatusCode.NoContent)

        val group = olena.changes(trip).group
        assertEquals("Lviv" to "UAH", group.name to group.currency)
        assertEquals(trip.me, group.myMemberId)
        assertEquals(trip.me, group.ownerId)
        assertEquals(
            listOf(MemberResponse(trip.me, "Olena Koval", hasAccount = true, isRemoved = false)),
            group.members,
        )

        assertEquals(emptyList(), taras.groups())
        assertProblem(taras.get(trip, "changes?after=0"), HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND)
        assertProblem(
            taras.put(trip, "expenses/${newId()}", taxi(trip.me)),
            HttpStatusCode.NotFound,
            ApiErrorCodes.NOT_FOUND,
        )
        assertProblem(
            taras.makeGroup(trip.copy(me = newId()), "Mine"),
            HttpStatusCode.Conflict,
            ApiErrorCodes.VERSION_CONFLICT,
        )
    }

    @Test
    fun theNewestGroupComesFirst() = split { olena, _ ->
        val first = olena.newGroup("First")
        val second = olena.newGroup("Second")

        assertEquals(listOf(second.id, first.id), olena.groups().map { it.id })
    }

    @Test
    fun onlyWhatChangedIsSent() = split { olena, _ ->
        val trip = olena.newGroup("Lviv")
        val marta = olena.addName(trip, "Marta")
        val taxi = newId()
        val hotel = newId()
        olena.put(trip, "expenses/$taxi", taxi(trip.me, marta)).expect(HttpStatusCode.NoContent)
        olena.put(trip, "expenses/$hotel", taxi(marta).copy(title = "Hotel")).expect(HttpStatusCode.NoContent)

        val all = olena.changes(trip)
        assertEquals(listOf(taxi, hotel), all.expenses.map { it.id })
        assertTrue(all.expenses[0].position < all.expenses[1].position)
        assertEquals(all.upTo, olena.groups().single().version)
        assertEquals(emptyList(), olena.changes(trip, all.upTo).expenses)

        val newTitle = taxi(trip.me, marta).copy(title = "Taxi home")
        olena.put(trip, "expenses/$taxi", newTitle).expect(HttpStatusCode.NoContent)
        olena.delete(trip, "expenses/$hotel").expect(HttpStatusCode.NoContent)

        val later = olena.changes(trip, all.upTo)
        val changed = later.expenses.single()
        assertEquals("Taxi home" to trip.me, changed.title to changed.changedBy)
        assertNotNull(changed.changedAt)
        assertEquals(all.expenses[0].position, changed.position)
        assertEquals(listOf(hotel), later.deletedExpenses)
    }

    @Test
    fun manyChangesComeInPages() = split { olena, _ ->
        val trip = olena.newGroup("Lviv")
        val marta = olena.addName(trip, "Marta")
        val expenses = List(150) { newId() }
        val settlements = List(100) { newId() }
        expenses.forEach { olena.put(trip, "expenses/$it", taxi(trip.me)).expect(HttpStatusCode.NoContent) }
        settlements.forEach {
            olena.put(trip, "settlements/$it", SettlementRequest(marta, trip.me, 100)).expect(HttpStatusCode.NoContent)
        }

        val first = olena.changes(trip)
        val second = olena.changes(trip, first.upTo)

        assertEquals(listOf(true, false), listOf(first.hasMore, second.hasMore))
        assertEquals(200, first.expenses.size + first.settlements.size)
        assertEquals(expenses, (first.expenses + second.expenses).map { it.id })
        assertEquals(settlements, (first.settlements + second.settlements).map { it.id })
    }

    @Test
    fun theLastEditWinsAndAnOldOneSentAgainUndoesNothing() = split { olena, taras ->
        val trip = olena.newGroup("Lviv")
        val tarasHere = olena.addName(trip, "T.")
        join(tarasHere, taras)
        val id = newId()
        val original = taxi(trip.me, tarasHere)
        olena.put(trip, "expenses/$id", original).expect(HttpStatusCode.NoContent)
        assertNull(olena.expense(trip, id)?.changedBy)

        val tarasEdit = original.copy(changeId = newId(), amountMinor = 500_00)
        taras.put(trip, "expenses/$id", tarasEdit).expect(HttpStatusCode.NoContent)
        // Olena's phone never got the first answer.
        olena.put(trip, "expenses/$id", original).expect(HttpStatusCode.NoContent)
        assertEquals(500_00L to tarasHere, olena.expense(trip, id)?.let { it.amountMinor to it.changedBy })

        olena.put(
            trip,
            "expenses/$id",
            original.copy(changeId = newId(), title = "Bus"),
        ).expect(HttpStatusCode.NoContent)
        val last = taras.expense(trip, id)
        assertEquals(Triple("Bus", 300_00L, trip.me), last?.let { Triple(it.title, it.amountMinor, it.changedBy) })
    }

    @Test
    fun deletedStaysDeleted() = split { olena, taras ->
        val trip = olena.newGroup("Lviv")
        val tarasHere = olena.addName(trip, "Taras")
        join(tarasHere, taras)
        val id = newId()
        olena.put(trip, "expenses/$id", taxi(trip.me)).expect(HttpStatusCode.NoContent)

        repeat(2) { taras.delete(trip, "expenses/$id").expect(HttpStatusCode.NoContent) }
        olena.put(trip, "expenses/$id", taxi(trip.me).copy(title = "Bus")).expect(HttpStatusCode.NoContent)

        assertNull(olena.expense(trip, id))
        // Never sent before it was deleted.
        olena.delete(trip, "expenses/${newId()}").expect(HttpStatusCode.NoContent)
    }

    @Test
    fun editsAtTheSameMomentLoseNoVersion() = split { olena, _ ->
        val trip = olena.newGroup("Lviv")
        val ids = List(20) { newId() }
        coroutineScope {
            ids.map { async { olena.put(trip, "expenses/$it", taxi(trip.me)).expect(HttpStatusCode.NoContent) } }
                .awaitAll()
        }

        val changes = olena.changes(trip)
        assertEquals(ids.toSet(), changes.expenses.map { it.id }.toSet())
        assertEquals(20, changes.expenses.map { it.position }.toSet().size)
    }

    @Test
    fun everythingWrongWithAnExpenseIsNamed() = split { olena, _ ->
        val trip = olena.newGroup("Lviv")
        val marta = olena.addName(trip, "Marta")
        suspend fun errorsOf(request: ExpenseRequest) = olena.put(trip, "expenses/${newId()}", request).fieldErrors()
        suspend fun splitErrors(kind: String, vararg values: Long?): Set<String> = errorsOf(
            taxi(trip.me).copy(
                split = SplitDto(
                    kind,
                    listOf(trip.me, marta).zip(values).map { (id, v) ->
                        ParticipantDto(id, v)
                    },
                ),
            ),
        ).keys

        assertEquals(
            mapOf(
                "title" to ValidationCodes.REQUIRED,
                "amountMinor" to ValidationCodes.INVALID_FORMAT,
                "paidBy" to ValidationCodes.INVALID_FORMAT,
                "split" to ValidationCodes.INVALID_FORMAT,
            ),
            errorsOf(ExpenseRequest(newId(), " ", 0, newId(), SplitDto(SplitKinds.EQUAL, emptyList()))),
        )
        assertEquals(
            setOf("amountMinor"),
            errorsOf(taxi(trip.me).copy(amountMinor = SplitRules.MAX_AMOUNT_MINOR + 1)).keys,
        )
        assertEquals(setOf("split"), errorsOf(taxi(trip.me, trip.me)).keys)
        assertEquals(setOf("split"), errorsOf(taxi(trip.me, newId())).keys)
        assertEquals(setOf("split"), splitErrors("thirds", 1, 2))
        assertEquals(setOf("split"), splitErrors(SplitKinds.EQUAL, 1, 1))
        assertEquals(setOf("split"), splitErrors(SplitKinds.EXACT, 100_00, 100_00))
        assertEquals(setOf("split"), splitErrors(SplitKinds.EXACT, Long.MAX_VALUE, Long.MIN_VALUE))
        assertEquals(setOf("split"), splitErrors(SplitKinds.SHARES, 1, 0))
        assertEquals(setOf("split"), splitErrors(SplitKinds.SHARES, 1, null))
        assertEquals(setOf("split"), splitErrors(SplitKinds.PERCENT, 50_00, 49_99))
        assertEquals(emptyList(), olena.changes(trip).expenses)

        assertEquals(setOf("name", "currency"), olena.makeGroup(Trip(newId(), newId()), " ", "GBP").fieldErrors().keys)
        val tooLong = MemberRequest("a".repeat(SplitRules.MAX_NAME_LENGTH + 1))
        assertEquals(
            mapOf("name" to ValidationCodes.TOO_LONG),
            olena.put(trip, "members/${newId()}", tooLong).fieldErrors(),
        )
    }

    @Test
    fun aRemovedMembersSharesGoToTheOthers() = split { olena, _ ->
        val trip = olena.newGroup("Lviv")
        val marta = olena.addName(trip, "Marta")
        val danylo = olena.addName(trip, "Danylo")
        suspend fun add(paidBy: String, kind: String, vararg shares: Pair<String, Long?>): String = newId().also {
            val split = SplitDto(kind, shares.map { (id, value) -> ParticipantDto(id, value) })
            olena.put(trip, "expenses/$it", taxi(paidBy).copy(amountMinor = 100_00, split = split))
                .expect(HttpStatusCode.NoContent)
        }
        val equal = add(marta, SplitKinds.EQUAL, trip.me to null, marta to null, danylo to null)
        // 20 : 50 of what Marta had, the remainder to Danylo, who paid.
        val percent = add(danylo, SplitKinds.PERCENT, trip.me to 20_00, marta to 30_00, danylo to 50_00)
        val exact = add(marta, SplitKinds.EXACT, trip.me to 20_00, marta to 50_00, danylo to 30_00)
        val hers = add(trip.me, SplitKinds.SHARES, marta to 2)
        val before = olena.changes(trip)

        assertEquals(setOf("shares"), olena.delete(trip, "members/$marta").fieldErrors().keys)
        repeat(2) { olena.delete(trip, "members/$marta?shares=redistribute").expect(HttpStatusCode.NoContent) }

        val after = olena.changes(trip, before.upTo)
        assertTrue(after.group.members.single { it.id == marta }.isRemoved)
        fun sharesIn(id: String) = after.expenses.single { it.id == id }.split.participants.associate {
            it.memberId to
                it.value
        }
        assertEquals(mapOf(trip.me to null, danylo to null), sharesIn(equal))
        assertEquals(mapOf(trip.me to 28_57L, danylo to 71_43L), sharesIn(percent))
        assertEquals(mapOf(trip.me to 40_00L, danylo to 60_00L), sharesIn(exact))
        // Nobody else shares it, and nobody has edited the others.
        assertTrue(after.expenses.none { it.id == hers || it.changedBy != null })

        // Somebody who was offline still has her in an expense: it is accepted.
        olena.put(trip, "expenses/${newId()}", taxi(marta, trip.me)).expect(HttpStatusCode.NoContent)
    }

    @Test
    fun onlyTheOwnerRemovesAndTheRemovedSeeNothingMore() = split { olena, taras ->
        val trip = olena.newGroup("Lviv")
        val tarasHere = olena.addName(trip, "Taras")
        val marta = olena.addName(trip, "Marta")
        join(tarasHere, taras)
        assertEquals(trip.me, taras.changes(trip).group.ownerId)

        assertProblem(
            taras.delete(trip, "members/$marta?shares=keep"),
            HttpStatusCode.Forbidden,
            SplitApiErrorCodes.NOT_OWNER,
        )
        assertProblem(
            olena.delete(trip, "members/${trip.me}?shares=keep"),
            HttpStatusCode.Conflict,
            SplitApiErrorCodes.MEMBER_IS_ME,
        )

        val phone = taras.connect()
        phone.nextText()
        olena.delete(trip, "members/$tarasHere?shares=keep").expect(HttpStatusCode.NoContent)
        assertEquals(SplitSignal.CHANGED, phone.nextText())
        phone.close()
        assertEquals(emptyList(), taras.groups())
        assertProblem(taras.get(trip, "changes?after=0"), HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND)
    }

    @Test
    fun anInvitedPersonJoinsAsTheName() = split { olena, taras ->
        val trip = olena.newGroup("Lviv")
        val name = olena.addName(trip, "T.")
        val phone = taras.connect()
        phone.nextText()
        repeat(2) { olena.invite(trip, name, "Taras").expect(HttpStatusCode.NoContent) }
        assertEquals(SplitSignal.CHANGED, phone.nextText())
        phone.close()

        val invitation = taras.invitations().single()
        assertEquals(Triple("Lviv", "Olena Koval", 2), with(invitation) { Triple(groupName, invitedBy, memberCount) })
        assertEquals(trip.me, olena.member(trip, name).invitedBy)
        assertEquals(emptyList(), taras.groups())
        // Somebody else's invitation doesn't exist.
        assertProblem(olena.accept(invitation), HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND)

        taras.accept(invitation).expect(HttpStatusCode.NoContent)

        assertProblem(taras.accept(invitation), HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND)
        val group = taras.changes(trip).group
        assertEquals(name to trip.me, group.myMemberId to group.ownerId)
        assertEquals(
            MemberResponse(name, "Taras Koval", hasAccount = true, isRemoved = false),
            olena.member(trip, name),
        )
        assertEquals(emptyList(), taras.invitations())
    }

    @Test
    fun invitationsAreRefusedDeclinedAndTakenBack() = split { olena, taras ->
        val trip = olena.newGroup("Lviv")
        val (first, second) = listOf("A", "B").map { olena.addName(trip, it) }
        suspend fun refused(member: String, person: String, status: HttpStatusCode, code: String) =
            assertProblem(olena.invite(trip, member, person), status, code)
        refused(first, "Nobody", HttpStatusCode.NotFound, SplitApiErrorCodes.PERSON_NOT_FOUND)
        refused(first, "Olena", HttpStatusCode.Conflict, SplitApiErrorCodes.PERSON_IN_GROUP)
        olena.signUp("Marta")
        olena.invite(trip, first, "Taras").expect(HttpStatusCode.NoContent)
        refused(second, "Taras", HttpStatusCode.Conflict, SplitApiErrorCodes.PERSON_IN_GROUP)
        refused(first, "Marta", HttpStatusCode.Conflict, SplitApiErrorCodes.MEMBER_TAKEN)
        refused(trip.me, "Marta", HttpStatusCode.Conflict, SplitApiErrorCodes.MEMBER_TAKEN)

        val id = taras.invitations().single().id
        taras.call(HttpMethod.Delete, "$INVITATIONS/$id").expect(HttpStatusCode.NoContent)
        assertNull(olena.member(trip, first).invitedBy)
        assertEquals(emptyList(), taras.groups())

        olena.invite(trip, second, "Taras").expect(HttpStatusCode.NoContent)
        olena.delete(trip, "members/$second/invitation").expect(HttpStatusCode.NoContent)
        assertEquals(emptyList(), taras.invitations())

        olena.invite(trip, second, "Taras").expect(HttpStatusCode.NoContent)
        olena.delete(trip, "members/$second?shares=keep").expect(HttpStatusCode.NoContent)
        assertEquals(emptyList(), taras.invitations())
    }

    @Test
    fun whoeverLeavesHandsTheGroupOverAndComesBackAsTheSameMember() = split { olena, taras ->
        val trip = olena.newGroup("Lviv")
        val tarasHere = olena.addName(trip, "T.")
        join(tarasHere, taras)
        olena.put(trip, "expenses/${newId()}", taxi(trip.me, tarasHere)).expect(HttpStatusCode.NoContent)

        olena.delete(trip, "me").expect(HttpStatusCode.NoContent)

        assertEquals(emptyList(), olena.groups())
        assertEquals(tarasHere, taras.changes(trip).group.ownerId)
        assertTrue(taras.member(trip, trip.me).isRemoved)
        assertEquals(1, taras.changes(trip).expenses.size)

        val again = taras.addName(trip, "Olena")
        taras.invite(trip, again, "Olena").expect(HttpStatusCode.NoContent)
        olena.accept(olena.invitations().single()).expect(HttpStatusCode.NoContent)
        val group = olena.changes(trip).group
        assertEquals(trip.me to tarasHere, group.myMemberId to group.ownerId)
        assertTrue(taras.member(trip, again).isRemoved)

        listOf(olena, taras).forEach { it.delete(trip, "me").expect(HttpStatusCode.NoContent) }
        assertEquals(0, count("split_group"))
    }

    @Test
    fun aNameWithExpensesBecomesWhoeverComesBack() = split { olena, taras ->
        val trip = olena.newGroup("Lviv")
        val former = olena.addName(trip, "T.")
        join(former, taras)
        taras.delete(trip, "me").expect(HttpStatusCode.NoContent)
        val again = olena.addName(trip, "Taras")
        olena.put(trip, "expenses/${newId()}", taxi(trip.me, again)).expect(HttpStatusCode.NoContent)

        olena.invite(trip, again, "Taras").expect(HttpStatusCode.NoContent)
        taras.accept(taras.invitations().single()).expect(HttpStatusCode.NoContent)

        assertEquals(again, taras.changes(trip).group.myMemberId)
        assertTrue(with(olena.member(trip, former)) { isRemoved && !hasAccount })
    }

    @Test
    fun whoeverScansACodeJoinsAsAFreeNameOrAsThemselves() = split { olena, taras ->
        val trip = olena.newGroup("Lviv")
        val (t, invited, gone) = listOf("T.", "M.", "Gone").map { olena.addName(trip, it) }
        val marta = olena.signUp("Marta")
        olena.invite(trip, invited, "Marta").expect(HttpStatusCode.NoContent)
        olena.delete(trip, "members/$gone?shares=keep").expect(HttpStatusCode.NoContent)
        val code = olena.newCode(trip)

        val offer = taras.open(code)
        assertEquals(Triple("Lviv", "Olena Koval", 3), with(offer) { Triple(groupName, invitedBy, memberCount) })
        assertEquals(listOf(FreeNameResponse(t, "T.")), offer.names)
        assertFalse(offer.isMember)
        assertEquals(emptyList(), taras.groups())
        // Her own invitation is no reason to hide the name from her.
        assertEquals(listOf(t, invited), marta.open(code).names.map { it.memberId })

        repeat(2) { assertEquals(trip.id, taras.join(code, t).read<JoinedGroupResponse>().groupId) }
        assertEquals(t, taras.changes(trip).group.myMemberId)
        assertTrue(taras.open(code).isMember)
        assertProblem(marta.join(code, t), HttpStatusCode.Conflict, SplitApiErrorCodes.MEMBER_TAKEN)
        assertProblem(marta.join(code, gone), HttpStatusCode.Conflict, SplitApiErrorCodes.MEMBER_TAKEN)

        marta.join(code).expect(HttpStatusCode.OK)
        val group = marta.changes(trip).group
        assertEquals("Marta Koval", group.members.single { it.id == group.myMemberId }.name)
        assertEquals(emptyList(), marta.invitations())
        assertNull(olena.member(trip, invited).invitedBy)
    }

    @Test
    fun whoeverComesBackWithACodeIsTheSameMember() = split { olena, taras ->
        val trip = olena.newGroup("Lviv")
        val t = olena.addName(trip, "T.")
        olena.addName(trip, "Free")
        val code = olena.newCode(trip)
        taras.join(code, t).expect(HttpStatusCode.OK)
        taras.delete(trip, "me").expect(HttpStatusCode.NoContent)

        assertEquals(emptyList(), taras.open(code).names)
        taras.join(code).expect(HttpStatusCode.OK)

        assertEquals(t to trip.me, with(taras.changes(trip).group) { myMemberId to ownerId })
    }

    @Test
    fun codesEndWithTimeByTheOwnerAndWhenSomebodyIsRemoved() = split { olena, taras ->
        val trip = olena.newGroup("Lviv")
        val t = olena.addName(trip, "T.")
        suspend fun assertEnded(code: String) = listOf(taras.openResponse(code), taras.join(code)).forEach {
            assertProblem(it, HttpStatusCode.NotFound, SplitApiErrorCodes.CODE_ENDED)
        }
        assertEnded("never-made")
        assertProblem(
            taras.call(HttpMethod.Post, "$GROUPS/${trip.id}/codes"),
            HttpStatusCode.NotFound,
            ApiErrorCodes.NOT_FOUND,
        )

        val old = olena.newCode(trip)
        expireCodes()
        assertEnded(old)

        val codes = List(2) { olena.newCode(trip) }
        assertEquals(2, count("split_join_code"))
        assertEquals(0, count("split_join_code WHERE code_hash IN ('${codes.joinToString("','")}')"))
        olena.delete(trip, "codes").expect(HttpStatusCode.NoContent)
        codes.forEach { assertEnded(it) }

        val photographed = olena.newCode(trip)
        taras.join(photographed, t).expect(HttpStatusCode.OK)
        assertProblem(taras.delete(trip, "codes"), HttpStatusCode.Forbidden, SplitApiErrorCodes.NOT_OWNER)
        taras.newCode(trip)
        olena.delete(trip, "members/$t?shares=keep").expect(HttpStatusCode.NoContent)
        assertEnded(photographed)

        // The last account leaves, and the codes go with the group.
        olena.newCode(trip)
        olena.delete(trip, "me").expect(HttpStatusCode.NoContent)
        assertEquals(0, count("split_join_code"))
    }

    @Test
    fun codesCannotBeGuessedOneAfterAnother() = split { _, taras ->
        val statuses = List(21) { taras.openResponse("guess-$it").status }

        assertEquals(HttpStatusCode.TooManyRequests, statuses.last())
        assertEquals(1, statuses.count { it == HttpStatusCode.TooManyRequests })
    }

    @Test
    fun aDeletedProfileTakesItsInvitationsAway() = split { olena, taras ->
        val trip = olena.newGroup("Lviv")
        val name = olena.addName(trip, "T.")
        olena.invite(trip, name, "Taras").expect(HttpStatusCode.NoContent)
        val before = olena.groups().single().version

        taras.call(HttpMethod.Post, "/v1/profile/delete", DeleteProfileRequest(Person.PASSWORD))
            .expect(HttpStatusCode.NoContent)

        assertNull(olena.member(trip, name).invitedBy)
        assertTrue(olena.groups().single().version > before)
    }

    @Test
    fun aSettlementIsRecordedOnceAndCanBeDeletedUnlessTheBankPaidIt() = split { olena, _ ->
        val trip = olena.newGroup("Lviv")
        val marta = olena.addName(trip, "Marta")
        val cash = newId()
        val bank = newId()
        repeat(2) {
            olena.put(
                trip,
                "settlements/$cash",
                SettlementRequest(marta, trip.me, 50_00),
            ).expect(HttpStatusCode.NoContent)
        }
        olena.put(trip, "settlements/$bank", SettlementRequest(trip.me, marta, 70_00, isBankPayment = true))
            .expect(HttpStatusCode.NoContent)
        val before = olena.changes(trip)
        assertEquals(listOf(cash to 50_00L, bank to 70_00L), before.settlements.map { it.id to it.amountMinor })

        olena.delete(trip, "settlements/$cash").expect(HttpStatusCode.NoContent)
        assertProblem(
            olena.delete(trip, "settlements/$bank"),
            HttpStatusCode.Conflict,
            SplitApiErrorCodes.SETTLEMENT_PAID_BY_BANK,
        )
        assertEquals(listOf(cash), olena.changes(trip, before.upTo).deletedSettlements)
        // Sent again after a lost answer: it stays deleted.
        olena.put(trip, "settlements/$cash", SettlementRequest(marta, trip.me, 50_00)).expect(HttpStatusCode.NoContent)
        assertEquals(listOf(bank), olena.changes(trip).settlements.map { it.id })

        val toMyself = SettlementRequest(marta, marta, 0)
        assertEquals(setOf("amountMinor", "to"), olena.put(trip, "settlements/${newId()}", toMyself).fieldErrors().keys)
    }

    @Test
    fun aBankPaymentIsOneExpenseAndNobodyElsesBusiness() = split { olena, taras ->
        val trip = olena.newGroup("Lviv")
        val tarasHere = olena.addName(trip, "Taras")
        join(tarasHere, taras)
        val id = newId()
        val paid = taxi(trip.me, tarasHere).copy(bankPaymentId = "line-1")
        olena.put(trip, "expenses/$id", paid).expect(HttpStatusCode.NoContent)

        assertEquals("line-1", olena.expense(trip, id)?.bankPaymentId)
        assertNull(taras.expense(trip, id)?.bankPaymentId)
        val edit = taxi(trip.me, tarasHere).copy(title = "Bus")
        taras.put(trip, "expenses/$id", edit).expect(HttpStatusCode.NoContent)
        assertEquals("Bus" to "line-1", olena.expense(trip, id)?.let { it.title to it.bankPaymentId })

        val other = olena.newGroup("Kyiv")
        val again = taxi(other.me).copy(bankPaymentId = "line-1")
        assertProblem(
            olena.put(other, "expenses/${newId()}", again),
            HttpStatusCode.Conflict,
            SplitApiErrorCodes.BANK_PAYMENT_USED,
        )
        olena.delete(trip, "expenses/$id").expect(HttpStatusCode.NoContent)
        olena.put(other, "expenses/${newId()}", again).expect(HttpStatusCode.NoContent)
    }

    @Test
    fun anIdOfAnotherGroupIsRefused() = split { olena, taras ->
        val trip = olena.newGroup("Lviv")
        val id = newId()
        olena.put(trip, "expenses/$id", taxi(trip.me)).expect(HttpStatusCode.NoContent)
        val other = taras.newGroup("Kyiv")

        val sameExpense = taras.put(other, "expenses/$id", taxi(other.me))
        assertProblem(sameExpense, HttpStatusCode.Conflict, ApiErrorCodes.VERSION_CONFLICT)
        assertProblem(taras.delete(other, "expenses/$id"), HttpStatusCode.NotFound, ApiErrorCodes.NOT_FOUND)
        val sameMember = taras.put(other, "members/${trip.me}", MemberRequest("Olena"))
        assertProblem(sameMember, HttpStatusCode.Conflict, ApiErrorCodes.VERSION_CONFLICT)
        assertNotNull(olena.expense(trip, id))
    }

    @Test
    fun whoeverDeletesTheirProfileStaysAsAName() = split { olena, taras ->
        val trip = olena.newGroup("Lviv")
        val tarasHere = olena.addName(trip, "T.")
        join(tarasHere, taras)
        val alone = olena.newGroup("Alone")
        val marta = olena.addName(alone, "Marta")
        olena.put(alone, "expenses/${newId()}", taxi(alone.me, marta)).expect(HttpStatusCode.NoContent)
        olena.put(alone, "settlements/${newId()}", SettlementRequest(marta, alone.me, 100))
            .expect(HttpStatusCode.NoContent)
        val id = newId()
        olena.put(trip, "expenses/$id", taxi(trip.me, tarasHere).copy(bankPaymentId = "line-1"))
            .expect(HttpStatusCode.NoContent)
        val before = taras.changes(trip)
        val phone = taras.connect()
        phone.nextText()

        olena.call(HttpMethod.Post, "/v1/profile/delete", DeleteProfileRequest(Person.PASSWORD))
            .expect(HttpStatusCode.NoContent)

        assertEquals(SplitSignal.CHANGED, phone.nextText())
        phone.close()
        val after = taras.changes(trip, before.upTo)
        assertTrue(after.upTo > before.upTo)
        assertEquals(tarasHere, after.group.ownerId)
        assertEquals(
            MemberResponse(trip.me, "Olena Koval", hasAccount = false, isRemoved = false),
            after.group.members.first(),
        )
        assertNotNull(taras.expense(trip, id))
        assertEquals(0, count("split_group WHERE id = '${alone.id}'"))
    }
}

/** A group, and the id of whoever made it in it. */
private data class Trip(val id: String, val me: String)

private class SplitScope(private val postgres: PostgreSQLContainer) {
    /** As an accepted invitation will do it. */
    fun join(memberId: String, person: Person) = sql { statement ->
        val joinedAt = System.currentTimeMillis()
        statement.executeUpdate(
            "UPDATE split_member SET user_id = '${person.id}', joined_at = $joinedAt WHERE id = '$memberId'",
        )
    }

    fun expireCodes() = sql { it.executeUpdate("UPDATE split_join_code SET expires_at = 0") }

    fun count(what: String): Int = sql { statement ->
        statement.executeQuery("SELECT count(*) FROM $what").use {
            it.next()
            it.getInt(1)
        }
    }

    private fun <R> sql(block: (java.sql.Statement) -> R): R =
        DriverManager.getConnection(postgres.jdbcUrl, postgres.username, postgres.password).use { connection ->
            connection.createStatement().use(block)
        }
}

private fun split(test: suspend SplitScope.(olena: Person, taras: Person) -> Unit) = withPostgres { postgres ->
    withMailpit { mailpit ->
        testApplication {
            serverOn(postgres, mailpit)
            val olena = signUp(mailpit, "Olena")
            SplitScope(postgres).test(olena, olena.signUp("Taras"))
        }
    }
}

private suspend fun Person.newGroup(name: String): Trip =
    Trip(newId(), newId()).also { makeGroup(it, name).expect(HttpStatusCode.NoContent) }

private suspend fun Person.makeGroup(trip: Trip, name: String, currency: String = "UAH"): HttpResponse =
    call(HttpMethod.Put, "$GROUPS/${trip.id}", GroupRequest(name, currency, trip.me))

private suspend fun Person.addName(trip: Trip, name: String): String = newId().also { id ->
    repeat(2) { put(trip, "members/$id", MemberRequest(name)).expect(HttpStatusCode.NoContent) }
}

private suspend fun Person.invite(trip: Trip, memberId: String, firstName: String) =
    put(trip, "members/$memberId/invitation", InvitationRequest("${firstName.lowercase()}@example.com"))

private suspend fun Person.invitations(): List<InvitationResponse> =
    call(HttpMethod.Get, INVITATIONS).read<InvitationsResponse>().invitations

private suspend fun Person.accept(invitation: InvitationResponse) =
    call(HttpMethod.Put, "$INVITATIONS/${invitation.id}/accepted")

private suspend fun Person.newCode(trip: Trip): String =
    call(HttpMethod.Post, "$GROUPS/${trip.id}/codes").read<NewJoinCodeResponse>().code

private suspend fun Person.openResponse(code: String) =
    call(HttpMethod.Post, "/v1/split/codes/opened", JoinCodeRequest(code))

private suspend fun Person.open(code: String): JoinCodeResponse = openResponse(code).read()

private suspend fun Person.join(code: String, memberId: String? = null) =
    call(HttpMethod.Post, "/v1/split/codes/joined", JoinGroupRequest(code, memberId))

private suspend fun Person.member(trip: Trip, id: String): MemberResponse =
    changes(trip).group.members.single { it.id == id }

private suspend fun Person.groups(): List<GroupVersionResponse> =
    call(HttpMethod.Get, GROUPS).read<GroupsResponse>().groups

private suspend fun Person.changes(trip: Trip, after: Long = 0): GroupChangesResponse = get(
    trip,
    "changes?after=$after",
).read()

private suspend fun Person.expense(trip: Trip, id: String): ExpenseResponse? =
    changes(trip).expenses.singleOrNull { it.id == id }

private suspend fun Person.get(trip: Trip, path: String) = call(HttpMethod.Get, "$GROUPS/${trip.id}/$path")

private suspend fun Person.put(trip: Trip, path: String, body: Any) = call(
    HttpMethod.Put,
    "$GROUPS/${trip.id}/$path",
    body,
)

private suspend fun Person.delete(trip: Trip, path: String) = call(HttpMethod.Delete, "$GROUPS/${trip.id}/$path")

/** 300,00 that [paidBy] paid for themselves and [others], a change of its own each time. */
private fun taxi(paidBy: String, vararg others: String) = ExpenseRequest(
    changeId = newId(),
    title = "Taxi",
    amountMinor = 300_00,
    paidBy = paidBy,
    split = SplitDto(SplitKinds.EQUAL, (listOf(paidBy) + others).map { ParticipantDto(it) }),
)

private fun newId() = UUID.randomUUID().toString()

private const val GROUPS = "/v1/split/groups"
private const val INVITATIONS = "/v1/split/invitations"
