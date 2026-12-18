package io.github.patrikstar.plaza.feature.split.data

import io.github.patrikstar.plaza.feature.split.domain.Expense
import io.github.patrikstar.plaza.feature.split.domain.ExpenseId
import io.github.patrikstar.plaza.feature.split.domain.Group
import io.github.patrikstar.plaza.feature.split.domain.GroupDetails
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.Member
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money

/**
 * Demo data covering every balance case: owed to me, I owe, settled, another currency.
 * Every expense is shared by all members; balances match `myBalance` (checked by `SampleGroupsTest`).
 */
internal object SampleGroups {

    val details: List<GroupDetails> = listOf(
        details(
            id = "lviv",
            name = "Weekend in Lviv",
            currency = Currency.UAH,
            balanceMinor = 230_00,
            others = listOf("olena" to "Olena", "taras" to "Taras", "andrii" to "Andrii"),
            expenses = listOf(
                Triple("Museum tickets", 1_200_00L, "taras"),
                Triple("Dinner at the market square", 2_680_00L, "olena"),
                Triple("Hotel, 2 nights", 1_600_00L, ME),
            ),
        ),
        details(
            id = "flat",
            name = "Flat on Khreshchatyk",
            currency = Currency.UAH,
            balanceMinor = -1_450_00,
            others = listOf("iryna" to "Iryna", "maksym" to "Maksym"),
            expenses = listOf(
                Triple("Internet", 1_800_00L, "maksym"),
                Triple("Utilities", 900_00L, ME),
                Triple("Rent, December", 4_350_00L, "iryna"),
            ),
        ),
        details(
            id = "bukovel",
            name = "Ski trip to Bukovel",
            currency = Currency.UAH,
            balanceMinor = 0,
            others = listOf(
                "olena" to "Olena",
                "taras" to "Taras",
                "andrii" to "Andrii",
                "sofiia" to "Sofiia",
                "bohdan" to "Bohdan",
            ),
            expenses = listOf(
                Triple("Chalet", 30_000_00L, "andrii"),
                Triple("Ski passes", 6_000_00L, ME),
            ),
        ),
        details(
            id = "berlin",
            name = "KotlinConf Berlin",
            currency = Currency.EUR,
            balanceMinor = 42_50,
            others = listOf("anna" to "Anna"),
            expenses = listOf(Triple("Dinner after the keynote", 85_00L, ME)),
        ),
    )

    val all: List<Group> = details.map { it.group }

    private const val ME = "me"

    private fun details(
        id: String,
        name: String,
        currency: Currency,
        balanceMinor: Long,
        others: List<Pair<String, String>>,
        expenses: List<Triple<String, Long, String>>,
    ): GroupDetails {
        val members = listOf(Member(MemberId(ME), "Dmytro", isMe = true)) +
            others.map { (memberId, memberName) -> Member(MemberId(memberId), memberName, isMe = false) }
        return GroupDetails(
            group = Group(
                id = GroupId(id),
                name = name,
                currency = currency,
                myBalance = Money(balanceMinor, currency),
                memberCount = members.size,
            ),
            members = members,
            expenses = expenses.mapIndexed { index, (title, amountMinor, payer) ->
                Expense(
                    id = ExpenseId("$id-${index + 1}"),
                    title = title,
                    amount = Money(amountMinor, currency),
                    paidBy = MemberId(payer),
                    participants = members.map { it.id },
                )
            },
        )
    }
}
