package io.github.patrikstar.plaza.feature.marketplace.ui.form

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.designsystem.component.PlazaPhoto
import io.github.patrikstar.plaza.core.designsystem.component.SectionHeader
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.marketplace.presentation.form.FormPhoto
import io.github.patrikstar.plaza.feature.marketplace.presentation.form.ListingField
import io.github.patrikstar.plaza.feature.marketplace.presentation.form.ListingFormIntent
import io.github.patrikstar.plaza.feature.marketplace.presentation.form.ListingFormUiState
import io.github.patrikstar.plaza.feature.marketplace.ui.photo.PhotoPicker
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.Res
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.form_photo
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.form_photo_cover
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.form_photo_make_cover
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.form_photo_remove
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.form_photos
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.form_photos_add
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.form_photos_hint
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.form_photos_required
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.ic_add
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.ic_cancel
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The first photo is the cover; a tap on another one makes it the cover. */
@Composable
internal fun FormPhotos(
    state: ListingFormUiState,
    picker: PhotoPicker,
    onIntent: (ListingFormIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs)) {
        SectionHeader(stringResource(Res.string.form_photos, state.photos.size, state.maxPhotos))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
        ) {
            state.photos.forEachIndexed { index, photo ->
                PhotoTile(photo, number = index + 1, onIntent)
            }
            if (state.canAddPhotos) AddTile(picker)
        }
        when {
            ListingField.Photos in state.errors -> FormError(stringResource(Res.string.form_photos_required))
            state.photos.size > 1 -> Text(
                stringResource(Res.string.form_photos_hint),
                style = PlazaTheme.typography.caption,
                color = PlazaTheme.colors.textSecondary,
            )
        }
    }
}

@Composable
private fun PhotoTile(photo: FormPhoto, number: Int, onIntent: (ListingFormIntent) -> Unit) {
    val isCover = number == 1
    val description = stringResource(Res.string.form_photo, number)
    val modifier = Modifier.fillMaxSize().clickable(
        enabled = !isCover,
        onClickLabel = stringResource(Res.string.form_photo_make_cover),
    ) { onIntent(ListingFormIntent.CoverSelected(photo.id)) }
    Box(Modifier.size(TILE_SIZE).clip(RoundedCornerShape(PlazaRadius.md))) {
        when (photo) {
            is FormPhoto.Published -> PlazaPhoto(photo.previewUrl, description, modifier)
            is FormPhoto.New -> PlazaPhoto(photo.picture.preview, description, modifier)
        }
        if (isCover) {
            Text(
                text = stringResource(Res.string.form_photo_cover),
                style = PlazaTheme.typography.caption,
                color = PlazaTheme.colors.textPrimary,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(PlazaSpacing.xxs)
                    .background(PlazaTheme.colors.surfaceDefault, RoundedCornerShape(PlazaRadius.full))
                    .padding(horizontal = PlazaSpacing.xs),
            )
        }
        IconButton(
            onClick = { onIntent(ListingFormIntent.PhotoRemoved(photo.id)) },
            modifier = Modifier.align(Alignment.TopEnd),
        ) {
            Icon(
                painter = painterResource(Res.drawable.ic_cancel),
                contentDescription = stringResource(Res.string.form_photo_remove, number),
                modifier = Modifier
                    .background(PlazaTheme.colors.surfaceDefault, CircleShape)
                    .padding(PlazaSpacing.xxs)
                    .size(16.dp),
                tint = PlazaTheme.colors.textPrimary,
            )
        }
    }
}

@Composable
private fun AddTile(picker: PhotoPicker) {
    Surface(
        onClick = picker.open,
        modifier = Modifier.size(TILE_SIZE),
        enabled = !picker.isReading,
        shape = RoundedCornerShape(PlazaRadius.md),
        color = PlazaTheme.colors.surfaceDefault,
        contentColor = PlazaTheme.colors.textPrimary,
    ) {
        Column(verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            if (picker.isReading) {
                CircularProgressIndicator(Modifier.size(24.dp))
            } else {
                Icon(painterResource(Res.drawable.ic_add), contentDescription = null)
            }
            Text(stringResource(Res.string.form_photos_add), style = PlazaTheme.typography.caption)
        }
    }
}

private val TILE_SIZE = 112.dp
