package io.github.patrikstar.plaza.feature.split.presentation

import io.github.patrikstar.plaza.feature.split.domain.Member

internal val meFirstThenByName: Comparator<Member> = compareByDescending<Member> { it.isMe }.thenBy { it.name }
