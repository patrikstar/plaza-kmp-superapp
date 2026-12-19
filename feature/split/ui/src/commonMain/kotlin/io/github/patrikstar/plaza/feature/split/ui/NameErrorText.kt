package io.github.patrikstar.plaza.feature.split.ui

import androidx.compose.runtime.Composable
import io.github.patrikstar.plaza.feature.split.presentation.NameError
import io.github.patrikstar.plaza.feature.split.ui.resources.Res
import io.github.patrikstar.plaza.feature.split.ui.resources.name_error_duplicate
import io.github.patrikstar.plaza.feature.split.ui.resources.name_error_required
import io.github.patrikstar.plaza.feature.split.ui.resources.name_error_too_long
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun nameErrorText(error: NameError, maxLength: Int): String = when (error) {
    NameError.Required -> stringResource(Res.string.name_error_required)
    NameError.TooLong -> stringResource(Res.string.name_error_too_long, maxLength)
    NameError.Duplicate -> stringResource(Res.string.name_error_duplicate)
}
