package io.github.patrikstar.plaza.feature.split.ui

import androidx.compose.runtime.Composable
import io.github.patrikstar.plaza.feature.split.presentation.details.PersonUi
import io.github.patrikstar.plaza.feature.split.ui.resources.Res
import io.github.patrikstar.plaza.feature.split.ui.resources.group_details_you
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun personName(person: PersonUi): String = when (person) {
    PersonUi.You -> stringResource(Res.string.group_details_you)
    is PersonUi.Member -> person.name
}

/**
 * "Anna paid you", "You paid Anna", "Anna paid Olena": "you" mid-sentence needs its own string in English and in
 * languages that inflect it, so each case is a separate resource. A payment is never from me to me.
 */
@Composable
internal fun paymentText(
    from: PersonUi,
    to: PersonUi,
    betweenOthers: StringResource,
    toYou: StringResource,
    fromYou: StringResource,
): String = when {
    from is PersonUi.Member && to is PersonUi.Member -> stringResource(betweenOthers, from.name, to.name)
    from is PersonUi.Member -> stringResource(toYou, from.name)
    to is PersonUi.Member -> stringResource(fromYou, to.name)
    else -> error("A payment is never from me to me")
}
