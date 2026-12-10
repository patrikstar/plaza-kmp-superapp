package io.github.patrikstar.plaza.feature.split.data

import io.github.patrikstar.plaza.feature.split.domain.Group
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money

/** Demo data covering every balance case: owed to me, I owe, settled, another currency. */
internal object SampleGroups {
    val all: List<Group> = listOf(
        group("lviv", "Weekend in Lviv", Currency.UAH, balanceMinor = 23_000, members = 4),
        group("flat", "Flat on Khreshchatyk", Currency.UAH, balanceMinor = -145_000, members = 3),
        group("bukovel", "Ski trip to Bukovel", Currency.UAH, balanceMinor = 0, members = 6),
        group("berlin", "KotlinConf Berlin", Currency.EUR, balanceMinor = 4_250, members = 2),
    )

    private fun group(id: String, name: String, currency: Currency, balanceMinor: Long, members: Int) = Group(
        id = GroupId(id),
        name = name,
        currency = currency,
        myBalance = Money(balanceMinor, currency),
        memberCount = members,
    )
}
