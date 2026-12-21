package io.github.patrikstar.plaza.feature.chat.domain

/**
 * What a payment in Banking is for, as the text it is given and Banking doesn't read (ADR-030, ADR-031). The payment is
 * made on Banking's screens; the reference is how Chat finds it and shows it on the right card.
 */
public sealed interface PaymentReference {
    /** Starts with [PREFIX]. */
    public val value: String

    /** I send money: the message [messageId] appears in [conversationId] once the payment is made. */
    public data class Transfer(val conversationId: ConversationId, val messageId: MessageId) : PaymentReference {
        // The conversation last: its id has the separator in it.
        override val value: String get() = "$TRANSFER${messageId.value}$SEPARATOR${conversationId.value}"
    }

    /** I pay what was asked for in [requestId]. */
    public data class PaidRequest(val requestId: MessageId) : PaymentReference {
        override val value: String get() = "$PAID_REQUEST${requestId.value}"
    }

    /** The other person paid what I asked for in [requestId]: the id of the incoming payment. */
    public data class PaidToMe(val requestId: MessageId) : PaymentReference {
        override val value: String get() = "$PAID_TO_ME${requestId.value}"
    }

    public companion object {
        public const val PREFIX: String = "chat:"
        private const val SEPARATOR = ":"
        private const val TRANSFER = "${PREFIX}transfer:"
        private const val PAID_REQUEST = "${PREFIX}request:"
        private const val PAID_TO_ME = "${PREFIX}incoming:"

        /** `null` when it isn't one of Chat's. */
        public fun parse(value: String): PaymentReference? = when {
            value.startsWith(TRANSFER) -> {
                val messageId = value.removePrefix(TRANSFER).substringBefore(SEPARATOR)
                val conversationId = value.removePrefix(TRANSFER).substringAfter(SEPARATOR, missingDelimiterValue = "")
                if (messageId.isEmpty() || conversationId.isEmpty()) {
                    null
                } else {
                    Transfer(ConversationId(conversationId), MessageId(messageId))
                }
            }
            value.startsWith(PAID_REQUEST) -> PaidRequest(MessageId(value.removePrefix(PAID_REQUEST)))
            value.startsWith(PAID_TO_ME) -> PaidToMe(MessageId(value.removePrefix(PAID_TO_ME)))
            else -> null
        }
    }
}
