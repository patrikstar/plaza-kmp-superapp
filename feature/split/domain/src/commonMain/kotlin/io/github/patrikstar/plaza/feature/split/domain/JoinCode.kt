package io.github.patrikstar.plaza.feature.split.domain

/** The secret in a group's QR code (ADR-053): whoever has it can join for 24 hours. */
public data class JoinCode(val value: String) {
    /** What the picture says. */
    val link: String get() = LINK_PREFIX + value

    public companion object {
        private const val LINK_PREFIX = "plaza://split/join/"
        private val secret = Regex("[A-Za-z0-9_-]{1,64}")

        /** `null` when [text] is from some other QR code. */
        public fun fromLink(text: String): JoinCode? {
            if (!text.startsWith(LINK_PREFIX)) return null
            return text.removePrefix(LINK_PREFIX).takeIf(secret::matches)?.let(::JoinCode)
        }
    }
}

/**
 * The group that a scanned [JoinCode] leads to.
 *
 * @property invitedBy a name.
 * @property names who I could be: members who are only names. Empty when I was in the group before, because I become the same
 *   member again.
 * @property isMember I am in the group already.
 */
public data class JoinOffer(
    val groupName: String,
    val invitedBy: String,
    val memberCount: Int,
    val names: List<FreeName>,
    val isMember: Boolean,
)

public data class FreeName(val id: MemberId, val name: String)
