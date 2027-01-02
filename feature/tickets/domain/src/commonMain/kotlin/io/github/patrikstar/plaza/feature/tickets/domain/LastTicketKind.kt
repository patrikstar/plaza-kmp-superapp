package io.github.patrikstar.plaza.feature.tickets.domain

/** What one can buy tickets for. */
public enum class TicketKind { Trains, Cinema }

/** What I looked at last, on this device. */
public interface LastTicketKind {
    /** Trains, when there was nothing yet. */
    public suspend fun get(): TicketKind

    /** Best effort: a full disk only means that it isn't remembered. */
    public suspend fun set(kind: TicketKind)
}
