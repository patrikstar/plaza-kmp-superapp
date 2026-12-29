package io.github.patrikstar.plaza.feature.split.data

import io.github.patrikstar.plaza.feature.split.database.SplitDao
import io.github.patrikstar.plaza.feature.split.domain.Expense
import io.github.patrikstar.plaza.feature.split.domain.ExpenseId
import io.github.patrikstar.plaza.feature.split.domain.Group
import io.github.patrikstar.plaza.feature.split.domain.GroupDetails
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.Member
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.Split
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money

/**
 * Groups covering every balance case: owed to me, I owe, settled, another currency.
 * Every expense is shared by all members; balances match `myBalance` (checked by `SampleGroupsTest`).
 */
internal object SampleGroups {

    private const val ME = "me"

    private val currentUser = Member(MemberId(ME), "Me", isMe = true, hasAccount = true, isOwner = true)

    val details: List<GroupDetails> = listOf(
        details(
            id = "lviv",
            name = "Weekend in Lviv",
            currency = Currency.UAH,
            balanceMinor = 230_00,
            others = listOf(
                SampleMember("olena", "Olena"),
                SampleMember("taras", "Taras"),
                SampleMember("andrii", "Andrii"),
            ),
            expenses = listOf(
                SampleExpense("Museum tickets", 1_200_00, "taras"),
                SampleExpense("Dinner at the market square", 2_680_00, "olena"),
                SampleExpense("Hotel, 2 nights", 1_600_00, ME),
            ),
        ),
        details(
            id = "flat",
            name = "Flat on Khreshchatyk",
            currency = Currency.UAH,
            balanceMinor = -1_450_00,
            others = listOf(SampleMember("iryna", "Iryna"), SampleMember("maksym", "Maksym")),
            expenses = listOf(
                SampleExpense("Internet", 1_800_00, "maksym"),
                SampleExpense("Utilities", 900_00, ME),
                SampleExpense("Rent, December", 4_350_00, "iryna"),
            ),
        ),
        details(
            id = "bukovel",
            name = "Ski trip to Bukovel",
            currency = Currency.UAH,
            balanceMinor = 0,
            others = listOf(
                SampleMember("olena", "Olena"),
                SampleMember("taras", "Taras"),
                SampleMember("andrii", "Andrii"),
                SampleMember("sofiia", "Sofiia"),
                SampleMember("bohdan", "Bohdan"),
            ),
            expenses = listOf(
                SampleExpense("Chalet", 30_000_00, "andrii"),
                SampleExpense("Ski passes", 6_000_00, ME),
            ),
        ),
        details(
            id = "berlin",
            name = "KotlinConf Berlin",
            currency = Currency.EUR,
            balanceMinor = 42_50,
            others = listOf(SampleMember("anna", "Anna")),
            expenses = listOf(SampleExpense("Dinner after the keynote", 85_00, ME)),
        ),
    )

    val all: List<Group> = details.map { it.group }

    private fun details(
        id: String,
        name: String,
        currency: Currency,
        balanceMinor: Long,
        others: List<SampleMember>,
        expenses: List<SampleExpense>,
    ): GroupDetails {
        val members = listOf(currentUser) +
            others.map { Member(MemberId(it.id), it.name, isMe = false) }
        return GroupDetails(
            group = Group(
                id = GroupId(id),
                name = name,
                currency = currency,
                myBalance = Money(balanceMinor, currency),
                memberCount = members.size,
            ),
            members = members,
            expenses = expenses.mapIndexed { index, expense ->
                Expense(
                    id = ExpenseId("$id-${index + 1}"),
                    title = expense.title,
                    amount = Money(expense.amountMinor, currency),
                    paidBy = MemberId(expense.paidBy),
                    split = Split.Equal(members.map { it.id }),
                )
            },
        )
    }
}

private data class SampleMember(val id: String, val name: String)

/** [paidBy] is a member id; every expense is shared by all members of the group. */
private data class SampleExpense(val title: String, val amountMinor: Long, val paidBy: String)

/** Stores the groups as they are, the first one as the newest. */
internal suspend fun SplitDao.insertSampleGroups(groups: List<GroupDetails> = SampleGroups.details) =
    groups.asReversed().forEachIndexed { groupIndex, details ->
        val groupId = details.group.id
        insertGroup(details.group.toEntity(position = groupIndex + 1L))
        insertMembers(details.members.mapIndexed { index, member -> member.toEntity(groupId, position = index + 1) })
        details.expenses.asReversed().forEachIndexed { index, expense ->
            insertExpense(expense.toEntity(groupId, position = index + 1L))
            insertParticipants(expense.participantEntities())
        }
    }
