package io.github.patrikstar.plaza.umbrella.shared

import io.github.patrikstar.plaza.core.common.toByteArray
import io.github.patrikstar.plaza.core.common.toNSData
import io.github.patrikstar.plaza.shared.kernel.Country
import io.github.patrikstar.plaza.shared.kernel.PhoneNumber
import platform.Foundation.NSData

/** The parts of the kernel that SwiftUI screens need. The kernel itself isn't exported: Swift gets no money math. */
object Kernel {
    /** ISO 3166-1 alpha-2, in no useful order: names and their order depend on the language. */
    val countryCodes: List<String> = Country.entries.map { it.code }

    /** A plus and digits, also unfinished, with spaces where people expect them. */
    fun formatPhone(input: String): String = PhoneNumber.format(input)

    /** Swift would have to copy a photo byte by byte, with a call into Kotlin for each. */
    fun bytes(data: NSData): ByteArray = data.toByteArray()

    /** The other way round. */
    fun data(bytes: ByteArray): NSData = bytes.toNSData()
}
