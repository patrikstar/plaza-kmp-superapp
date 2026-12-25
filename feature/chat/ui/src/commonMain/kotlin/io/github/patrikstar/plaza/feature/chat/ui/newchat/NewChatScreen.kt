package io.github.patrikstar.plaza.feature.chat.ui.newchat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.patrikstar.plaza.core.designsystem.component.InitialAvatar
import io.github.patrikstar.plaza.core.designsystem.component.LoadingPlaceholder
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaSheetHeader
import io.github.patrikstar.plaza.core.designsystem.component.PlazaTextField
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonCard
import io.github.patrikstar.plaza.core.designsystem.component.SkeletonRowLines
import io.github.patrikstar.plaza.core.designsystem.overlay.ScreenOverlays
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.chat.presentation.newchat.ContactItem
import io.github.patrikstar.plaza.feature.chat.presentation.newchat.NewChatIntent
import io.github.patrikstar.plaza.feature.chat.presentation.newchat.NewChatUiState
import io.github.patrikstar.plaza.feature.chat.presentation.newchat.NewChatViewModel
import io.github.patrikstar.plaza.feature.chat.presentation.newchat.PersonEmailError
import io.github.patrikstar.plaza.feature.chat.ui.resources.Res
import io.github.patrikstar.plaza.feature.chat.ui.resources.chats_open
import io.github.patrikstar.plaza.feature.chat.ui.resources.new_chat_add
import io.github.patrikstar.plaza.feature.chat.ui.resources.new_chat_contacts
import io.github.patrikstar.plaza.feature.chat.ui.resources.new_chat_email
import io.github.patrikstar.plaza.feature.chat.ui.resources.new_chat_email_invalid
import io.github.patrikstar.plaza.feature.chat.ui.resources.new_chat_email_me
import io.github.patrikstar.plaza.feature.chat.ui.resources.new_chat_email_no_account
import io.github.patrikstar.plaza.feature.chat.ui.resources.new_chat_email_required
import io.github.patrikstar.plaza.feature.chat.ui.resources.new_chat_loading
import io.github.patrikstar.plaza.feature.chat.ui.resources.new_chat_no_contacts
import io.github.patrikstar.plaza.feature.chat.ui.resources.new_chat_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Rendered inside the shell's bottom sheet (ADR-018); a tap on a person picks them, so there's no confirm action. */
@Composable
public fun NewChatRoute(
    modifier: Modifier = Modifier,
    viewModel: NewChatViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val overlays by viewModel.overlays.collectAsStateWithLifecycle()

    NewChatScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
    ScreenOverlays(overlays, onDismiss = viewModel::onDialogDismissed, onAction = viewModel::onDialogAction)
}

@Composable
internal fun NewChatScreen(
    state: NewChatUiState,
    onIntent: (NewChatIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        PlazaSheetHeader(
            title = stringResource(Res.string.new_chat_title),
            onCancel = { onIntent(NewChatIntent.CancelClicked) },
            confirmText = null,
        )
        AddPerson(state, onIntent)
        if (state.isLoading) {
            Box(Modifier.heightIn(min = 240.dp)) {
                LoadingPlaceholder(stringResource(Res.string.new_chat_loading), PaddingValues(PlazaSpacing.md)) {
                    repeat(3) { SkeletonCard(SkeletonRowLines) }
                }
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = PlazaSpacing.lg)) {
                item(key = "contacts") {
                    val isEmpty = state.contacts.isEmpty()
                    Text(
                        text = stringResource(
                            if (isEmpty) Res.string.new_chat_no_contacts else Res.string.new_chat_contacts,
                        ),
                        style = PlazaTheme.typography.caption,
                        color = PlazaTheme.colors.textSecondary,
                        modifier = Modifier.padding(horizontal = PlazaSpacing.md, vertical = PlazaSpacing.xs),
                    )
                }
                items(state.contacts, key = { it.id }) { contact ->
                    ContactRow(contact, onClick = { onIntent(NewChatIntent.ContactClicked(contact.id)) })
                }
            }
        }
    }
}

@Composable
private fun AddPerson(state: NewChatUiState, onIntent: (NewChatIntent) -> Unit) {
    // The field owns its text; the ViewModel gets every change.
    var email by rememberSaveable { mutableStateOf(state.email) }
    val focusManager = LocalFocusManager.current
    val submit = {
        focusManager.clearFocus()
        onIntent(NewChatIntent.AddClicked)
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
        modifier = Modifier.padding(horizontal = PlazaSpacing.md, vertical = PlazaSpacing.xs),
    ) {
        PlazaTextField(
            value = email,
            onValueChange = {
                email = it
                onIntent(NewChatIntent.EmailChanged(it))
            },
            label = stringResource(Res.string.new_chat_email),
            errorText = state.emailError?.let { emailErrorText(it) },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { submit() }),
        )
        PlazaButton(
            text = stringResource(Res.string.new_chat_add),
            onClick = submit,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun emailErrorText(error: PersonEmailError): String = when (error) {
    PersonEmailError.Required -> stringResource(Res.string.new_chat_email_required)
    PersonEmailError.InvalidFormat -> stringResource(Res.string.new_chat_email_invalid)
    PersonEmailError.NoAccount -> stringResource(Res.string.new_chat_email_no_account)
    PersonEmailError.Me -> stringResource(Res.string.new_chat_email_me)
}

@Composable
private fun ContactRow(contact: ContactItem, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = stringResource(Res.string.chats_open), onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = PlazaSpacing.md, vertical = PlazaSpacing.xs),
    ) {
        InitialAvatar(contact.name)
        Column {
            Text(contact.name, style = PlazaTheme.typography.body, color = PlazaTheme.colors.textPrimary)
            contact.email?.let {
                Text(it, style = PlazaTheme.typography.caption, color = PlazaTheme.colors.textSecondary)
            }
        }
    }
}

@Preview
@Composable
private fun NewChatPreview() {
    PlazaTheme(darkTheme = true) {
        NewChatScreen(
            state = NewChatUiState(
                isLoading = false,
                contacts = listOf(
                    ContactItem("1", "Marta Shevchenko", "marta@example.com"),
                    ContactItem("2", "Olena", email = null),
                ),
            ),
            onIntent = {},
        )
    }
}

@Preview
@Composable
private fun NewChatErrorPreview() {
    PlazaTheme(darkTheme = false) {
        NewChatScreen(
            state = NewChatUiState(isLoading = false, emailError = PersonEmailError.NoAccount),
            onIntent = {},
        )
    }
}
