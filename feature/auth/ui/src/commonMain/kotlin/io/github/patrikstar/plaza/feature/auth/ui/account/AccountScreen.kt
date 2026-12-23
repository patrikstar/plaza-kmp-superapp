package io.github.patrikstar.plaza.feature.auth.ui.account

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.InitialAvatar
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaAppBar
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaRowGroup
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.PlazaValueRow
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.component.sectionHeader
import io.github.patrikstar.plaza.core.designsystem.overlay.ConfirmDialog
import io.github.patrikstar.plaza.core.designsystem.overlay.ContentErrorMessage
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTint
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.core.presentation.ContentError
import io.github.patrikstar.plaza.feature.auth.presentation.account.AccountDialog
import io.github.patrikstar.plaza.feature.auth.presentation.account.AccountIntent
import io.github.patrikstar.plaza.feature.auth.presentation.account.AccountUiState
import io.github.patrikstar.plaza.feature.auth.presentation.account.AccountViewModel
import io.github.patrikstar.plaza.feature.auth.presentation.account.ProfileContent
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AccountIdentity
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.ProfilePart
import io.github.patrikstar.plaza.feature.auth.presentation.signup.BirthDateUi
import io.github.patrikstar.plaza.feature.auth.ui.label
import io.github.patrikstar.plaza.feature.auth.ui.resources.Res
import io.github.patrikstar.plaza.feature.auth.ui.resources.account_contacts
import io.github.patrikstar.plaza.feature.auth.ui.resources.account_delete_account
import io.github.patrikstar.plaza.feature.auth.ui.resources.account_demo
import io.github.patrikstar.plaza.feature.auth.ui.resources.account_email
import io.github.patrikstar.plaza.feature.auth.ui.resources.account_identity_confirmed
import io.github.patrikstar.plaza.feature.auth.ui.resources.account_identity_in_review
import io.github.patrikstar.plaza.feature.auth.ui.resources.account_identity_unconfirmed
import io.github.patrikstar.plaza.feature.auth.ui.resources.account_leave_demo
import io.github.patrikstar.plaza.feature.auth.ui.resources.account_leave_demo_body
import io.github.patrikstar.plaza.feature.auth.ui.resources.account_leave_demo_title
import io.github.patrikstar.plaza.feature.auth.ui.resources.account_loading
import io.github.patrikstar.plaza.feature.auth.ui.resources.account_locked_note
import io.github.patrikstar.plaza.feature.auth.ui.resources.account_name
import io.github.patrikstar.plaza.feature.auth.ui.resources.account_personal_data
import io.github.patrikstar.plaza.feature.auth.ui.resources.account_profile_retry
import io.github.patrikstar.plaza.feature.auth.ui.resources.account_profile_unavailable
import io.github.patrikstar.plaza.feature.auth.ui.resources.account_sign_out
import io.github.patrikstar.plaza.feature.auth.ui.resources.account_sign_out_body
import io.github.patrikstar.plaza.feature.auth.ui.resources.account_sign_out_title
import io.github.patrikstar.plaza.feature.auth.ui.resources.account_tab_title
import io.github.patrikstar.plaza.feature.auth.ui.resources.account_value_missing
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
public fun AccountRoute(
    modifier: Modifier = Modifier,
    viewModel: AccountViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    AccountScreen(
        state = state,
        onIntent = viewModel::onIntent,
        modifier = modifier,
        contentError = overlays.contentError,
        onRetry = viewModel::onContentRetry,
    )
    ScreenOverlays(
        overlays,
        onDismiss = viewModel::onDialogDismissed,
        onAction = viewModel::onDialogAction,
        featureDialog = { dialog, onDismiss ->
            when (dialog) {
                is AccountDialog.ConfirmSignOut -> ConfirmDialog(
                    title = stringResource(
                        if (dialog.isDemo) Res.string.account_leave_demo_title else Res.string.account_sign_out_title,
                    ),
                    body = stringResource(
                        if (dialog.isDemo) Res.string.account_leave_demo_body else Res.string.account_sign_out_body,
                    ),
                    confirmText = signOutText(dialog.isDemo),
                    onConfirm = { viewModel.onIntent(AccountIntent.SignOutConfirmed) },
                    onDismiss = onDismiss,
                    isDestructive = true,
                )
            }
        },
    )
}

@Composable
internal fun AccountScreen(
    state: AccountUiState,
    onIntent: (AccountIntent) -> Unit,
    modifier: Modifier = Modifier,
    contentError: ContentError? = null,
    onRetry: () -> Unit = {},
) {
    PlazaScreenScaffold(
        title = stringResource(Res.string.account_tab_title),
        modifier = modifier,
        appBar = PlazaAppBar.Centered,
    ) { contentPadding ->
        when {
            contentError != null -> ContentErrorMessage(contentError, onRetry, contentPadding)
            state.isLoading -> LoadingPlaceholder(stringResource(Res.string.account_loading), contentPadding) {
                repeat(3) { SkeletonCard(SkeletonRowLines) }
            }
            else -> AccountContent(state, onIntent, contentPadding)
        }
    }
}

@Composable
private fun AccountContent(state: AccountUiState, onIntent: (AccountIntent) -> Unit, contentPadding: PaddingValues) {
    val profile = state.profile as? ProfileContent.Loaded
    LazyColumn(
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
    ) {
        item(key = "person") { Person(state) }
        sectionHeader("contacts-header") { stringResource(Res.string.account_contacts) }
        item(key = "contacts") {
            PlazaRowGroup(listOfNotNull(ContactRow.Email, ContactRow.Phone.takeIf { profile != null })) { row ->
                when (row) {
                    ContactRow.Email -> PlazaValueRow(stringResource(Res.string.account_email), state.email)
                    ContactRow.Phone -> profile?.let { ProfileRow(ProfilePart.Phone, it.phone, it, onIntent) }
                }
            }
        }
        sectionHeader("personal-header") { stringResource(Res.string.account_personal_data) }
        item(key = "personal") {
            if (profile != null) {
                PersonalData(state.name, profile, onIntent)
            } else {
                PlazaRowGroup(listOf(state.name)) { name ->
                    PlazaValueRow(stringResource(Res.string.account_name), name)
                }
            }
        }
        profileNote(state.profile, onIntent)
        waysOut(state.isDemo, onIntent)
    }
}

private enum class ContactRow { Email, Phone }

@Composable
private fun PersonalData(name: String, profile: ProfileContent.Loaded, onIntent: (AccountIntent) -> Unit) {
    val birthDate = profile.birthDate?.let { PlazaStrings.longDate(it.day, it.month, it.year) }
    val country = profile.countryCode?.let { PlazaStrings.countryName(it) }
    PlazaRowGroup(
        listOf(ProfilePart.Name to name, ProfilePart.BirthDate to birthDate, ProfilePart.Country to country),
    ) { (part, value) -> ProfileRow(part, value, profile, onIntent) }
}

@Composable
private fun ProfileRow(
    part: ProfilePart,
    value: String?,
    profile: ProfileContent.Loaded,
    onIntent: (AccountIntent) -> Unit,
) {
    val canChange = part in profile.editable
    PlazaValueRow(
        label = part.label(),
        value = value ?: stringResource(Res.string.account_value_missing),
        onClick = if (canChange) ({ onIntent(AccountIntent.PartClicked(part)) }) else null,
        isLocked = !canChange,
    )
}

/** What there is to say about the profile under it. */
private fun LazyListScope.profileNote(profile: ProfileContent, onIntent: (AccountIntent) -> Unit) {
    when (profile) {
        ProfileContent.Loading -> item(key = "profile-loading") { SkeletonCard(SkeletonRowLines) }
        ProfileContent.Unavailable -> item(key = "profile-unavailable") {
            Note(stringResource(Res.string.account_profile_unavailable))
            TextButton(onClick = { onIntent(AccountIntent.ProfileRetryClicked) }) {
                Text(stringResource(Res.string.account_profile_retry), style = PlazaTheme.typography.label)
            }
        }
        is ProfileContent.Loaded -> if (profile.isAnythingLocked) {
            item(key = "profile-locked") { Note(stringResource(Res.string.account_locked_note)) }
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(
        text = text,
        style = PlazaTheme.typography.caption,
        color = PlazaTheme.colors.textSecondary,
        modifier = Modifier.padding(horizontal = PlazaSpacing.xs),
    )
}

@Composable
private fun Person(state: AccountUiState) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InitialAvatar(state.name, size = 64.dp)
        Column(verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xxs)) {
            Text(state.name, style = PlazaTheme.typography.headline, color = PlazaTheme.colors.textPrimary)
            if (state.isDemo) {
                StatusChip(stringResource(Res.string.account_demo), PlazaTint.Indigo)
            } else {
                state.identity?.let { StatusChip(it.label(), it.tint()) }
            }
        }
    }
}

@Composable
private fun StatusChip(text: String, tint: PlazaTint) {
    Text(
        text = text,
        style = PlazaTheme.typography.caption,
        color = tint.content,
        modifier = Modifier
            .background(tint.container, CircleShape)
            .padding(horizontal = PlazaSpacing.sm, vertical = PlazaSpacing.xxs),
    )
}

@Composable
private fun AccountIdentity.label(): String = stringResource(
    when (this) {
        AccountIdentity.Unconfirmed -> Res.string.account_identity_unconfirmed
        AccountIdentity.InReview -> Res.string.account_identity_in_review
        AccountIdentity.Confirmed -> Res.string.account_identity_confirmed
    },
)

private fun AccountIdentity.tint(): PlazaTint = when (this) {
    AccountIdentity.Unconfirmed -> PlazaTint.Coral
    AccountIdentity.InReview -> PlazaTint.Amber
    AccountIdentity.Confirmed -> PlazaTint.Mint
}

private fun LazyListScope.waysOut(isDemo: Boolean, onIntent: (AccountIntent) -> Unit) {
    item(key = "sign-out") {
        PlazaButton(
            text = signOutText(isDemo),
            onClick = { onIntent(AccountIntent.SignOutClicked) },
            style = PlazaButtonStyle.Secondary,
            modifier = Modifier.fillMaxWidth().padding(top = PlazaSpacing.md),
        )
    }
    if (isDemo) return
    item(key = "delete") {
        TextButton(
            onClick = { onIntent(AccountIntent.DeleteAccountClicked) },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.textButtonColors(contentColor = PlazaTheme.colors.amountNegative),
        ) {
            Text(stringResource(Res.string.account_delete_account), style = PlazaTheme.typography.label)
        }
    }
}

@Composable
private fun signOutText(isDemo: Boolean): String =
    stringResource(if (isDemo) Res.string.account_leave_demo else Res.string.account_sign_out)

@Preview
@Composable
private fun AccountPreview() {
    PlazaTheme(darkTheme = false) {
        AccountScreen(
            state = AccountUiState(
                isLoading = false,
                name = "Olena Koval",
                email = "olena.koval@example.com",
                identity = AccountIdentity.Confirmed,
                profile = ProfileContent.Loaded(
                    birthDate = BirthDateUi(epochDay = 7669, year = 1990, month = 12, day = 31),
                    countryCode = "UA",
                    phone = "+380 50 123 45 67",
                    editable = setOf(ProfilePart.Phone),
                ),
            ),
            onIntent = {},
        )
    }
}
