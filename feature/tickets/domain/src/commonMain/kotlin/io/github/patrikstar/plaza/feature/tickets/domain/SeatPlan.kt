package io.github.patrikstar.plaza.feature.tickets.domain

/**
 * Where the seats of an event are (ADR-056).
 *
 * @property sections in order, such as the carriages of a train.
 */
public data class SeatPlan(val sections: List<PlanSection>)

/** @property name what is written on it, such as the number of a carriage. */
public data class PlanSection(
    val id: String,
    val name: String,
    val width: Int,
    val height: Int,
    val seats: List<PlanSeat>,
    val shapes: List<PlanShape>,
)

/**
 * @property id unique in the whole plan.
 * @property number unique in its section.
 */
public data class PlanSeat(val id: String, val number: String, val seatClass: SeatClass, val area: PlanArea)

public data class PlanShape(val kind: PlanShapeKind, val area: PlanArea)

public enum class PlanShapeKind { Table, Wall }

/** In the units of the section's width and height, from its top left corner. */
public data class PlanArea(val x: Int, val y: Int, val width: Int, val height: Int)
