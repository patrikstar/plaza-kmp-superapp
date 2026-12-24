package io.github.patrikstar.plaza.umbrella.shared

import io.github.patrikstar.plaza.shared.kernel.Country
import io.github.patrikstar.plaza.shared.kernel.PhoneNumber

/** The parts of the kernel that SwiftUI fields need. The kernel itself isn't exported: Swift gets no money math. */
object Kernel {
    /** ISO 3166-1 alpha-2, in no useful order: names and their order depend on the language. */
    val countryCodes: List<String> = Country.entries.map { it.code }

    /** A plus and digits, also unfinished, with spaces where people expect them. */
    fun formatPhone(input: String): String = PhoneNumber.format(input)
}
