package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTint
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius

/**
 * A tinted square with one [symbol] at the start of a list row: a currency sign, the first letter of a group or a shop.
 * People get the round [InitialAvatar]. Decorative: the row's title is what screen readers read.
 */
@Composable
public fun TintTile(symbol: String, tint: PlazaTint, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(TileSize)
            .background(tint.container, RoundedCornerShape(PlazaRadius.md))
            .clearAndSetSemantics { },
    ) {
        Text(symbol, style = PlazaTheme.typography.rowTitle, color = tint.content)
    }
}

/** The first letter of [name] on the tint that belongs to that name. */
@Composable
public fun TintTile(name: String, modifier: Modifier = Modifier) {
    TintTile(symbol = name.firstGrapheme().uppercase(), tint = PlazaTint.of(name), modifier = modifier)
}

private val TileSize = 44.dp

@Preview
@Composable
private fun TintTilePreview() {
    PlazaTheme(darkTheme = true) {
        Row { PlazaTint.entries.forEach { TintTile(symbol = "₴", tint = it) } }
    }
}
