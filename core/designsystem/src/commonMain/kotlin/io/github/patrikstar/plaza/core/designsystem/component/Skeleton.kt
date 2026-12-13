package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing

/**
 * A loading screen made of skeletons instead of a spinner: it shows the layout that is coming, so content doesn't
 * jump when it arrives. Screen readers hear one [contentDescription] ("Loading groups") for the whole block.
 */
@Composable
public fun LoadingPlaceholder(
    contentDescription: String,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(contentPadding)
            .clearAndSetSemantics { this.contentDescription = contentDescription },
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
        content = content,
    )
}

/** A card of skeleton bars, one per entry of [lines] (width × height), e.g. a title line and a caption line. */
@Composable
public fun SkeletonCard(
    lines: List<DpSize>,
    modifier: Modifier = Modifier,
) {
    PlazaCard(modifier = modifier.fillMaxWidth()) {
        lines.forEach { line -> SkeletonBar(width = line.width, height = line.height) }
    }
}

@Composable
public fun SkeletonBar(
    width: Dp,
    height: Dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(PlazaRadius.sm))
            .background(PlazaTheme.colors.surfaceRaised),
    )
}

/** Title + caption: the skeleton of a typical [PlazaListRow]. */
public val SkeletonRowLines: List<DpSize> = listOf(DpSize(160.dp, 20.dp), DpSize(80.dp, 12.dp))

@Preview
@Composable
private fun LoadingPlaceholderPreview() {
    PlazaTheme(darkTheme = true) {
        LoadingPlaceholder(contentDescription = "Loading", contentPadding = PaddingValues(PlazaSpacing.md)) {
            SkeletonCard(listOf(DpSize(80.dp, 12.dp), DpSize(180.dp, 36.dp)))
            repeat(3) { SkeletonCard(SkeletonRowLines) }
        }
    }
}
