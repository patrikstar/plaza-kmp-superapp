package io.github.patrikstar.plaza.feature.marketplace.ui.form

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import io.github.patrikstar.plaza.feature.marketplace.presentation.form.ListingField
import kotlin.math.roundToInt

/**
 * Scrolls the form to one of its fields. Not a `BringIntoViewRequester`: the form scrolls under the button at the
 * bottom, so a field can count as visible while the button covers it.
 */
@Stable
internal class FormScroll(val state: ScrollState) {
    private val tops = mutableMapOf<ListingField, Int>()

    fun place(field: ListingField, top: Int) {
        tops[field] = top
    }

    suspend fun show(field: ListingField) {
        tops[field]?.let { state.animateScrollTo(it) }
    }
}

/** Tells [scroll] where [field] is. Only for direct children of the scrolled column. */
internal fun Modifier.formField(scroll: FormScroll, field: ListingField): Modifier =
    onPlaced { scroll.place(field, it.positionInParent().y.roundToInt()) }

@Composable
internal fun rememberFormScroll(): FormScroll {
    val state = rememberScrollState()
    return remember(state) { FormScroll(state) }
}
