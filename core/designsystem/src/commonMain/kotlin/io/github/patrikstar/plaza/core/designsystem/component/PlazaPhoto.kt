package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme

/**
 * A photo from an address; until it is here, and when it can't be loaded, there is a muted box in its place.
 * [modifier] gives the size and the shape.
 *
 * @param contentDescription `null` when the text next to it says the same.
 */
@Composable
public fun PlazaPhoto(
    url: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    Photo(url, contentDescription, modifier, contentScale)
}

/** One that is still only on this device: [jpeg] is the file's content. */
@Composable
public fun PlazaPhoto(
    jpeg: ByteArray,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    Photo(jpeg, contentDescription, modifier, contentScale)
}

@Composable
private fun Photo(model: Any, contentDescription: String?, modifier: Modifier, contentScale: ContentScale) {
    AsyncImage(
        model = model,
        contentDescription = contentDescription,
        modifier = modifier.background(PlazaTheme.colors.surfaceMuted),
        contentScale = contentScale,
    )
}

@Preview
@Composable
private fun PlazaPhotoPreview() {
    PlazaTheme(darkTheme = true) {
        PlazaPhoto(url = "", contentDescription = "Not loaded yet", modifier = Modifier.size(96.dp))
    }
}
