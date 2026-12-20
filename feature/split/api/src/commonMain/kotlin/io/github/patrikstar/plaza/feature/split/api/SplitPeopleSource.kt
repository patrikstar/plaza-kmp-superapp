package io.github.patrikstar.plaza.feature.split.api

import kotlinx.coroutines.flow.Flow

/**
 * The people I share groups with, as other mini-apps see them (ADR-030): Banking suggests them as recipients. Names
 * only; Split keeps no account numbers.
 */
public fun interface SplitPeopleSource {
    /** Everyone but me in my groups, removed members left out, each name once, by name. */
    public fun observePeople(): Flow<List<SplitPerson>>
}

/** [groupName]: one group they are in, to tell two people with the same first name apart. */
public data class SplitPerson(
    val name: String,
    val groupName: String,
)
