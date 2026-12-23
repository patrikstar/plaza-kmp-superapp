package io.github.patrikstar.plaza.feature.banking.ui.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import io.github.patrikstar.plaza.core.designsystem.component.TintTile
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTint
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.banking.presentation.overview.OverviewIntent
import io.github.patrikstar.plaza.feature.banking.presentation.overview.OverviewSlide
import io.github.patrikstar.plaza.feature.banking.ui.card.BankCardView
import io.github.patrikstar.plaza.feature.banking.ui.card.CARD_ASPECT_RATIO
import io.github.patrikstar.plaza.feature.banking.ui.card.previewFace
import io.github.patrikstar.plaza.feature.banking.ui.resources.Res
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_issue_card
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_issue_card_body
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_open_another_account
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_open_another_account_body
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_open_card
import io.github.patrikstar.plaza.feature.banking.ui.resources.overview_open_history
import org.jetbrains.compose.resources.stringResource

/**
 * My accounts and then my cards, one page each (ADR-041 Amendment 3). Edge to edge, so the next page peeks in and says
 * "swipe me". An account looks like a surface with money, a card like a card: they are told apart before reading.
 *
 * @param slides the state that [pagerState] counts its pages from, so the two never disagree.
 */
@Composable
internal fun OverviewSlider(
    pagerState: PagerState,
    slides: State<List<OverviewSlide>>,
    sides: PaddingValues,
    onIntent: (OverviewIntent) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(PlazaSpacing.sm)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val start = sides.calculateStartPadding(LayoutDirection.Ltr)
            val pageWidth = min(maxWidth - start - sides.calculateEndPadding(LayoutDirection.Ltr) - Peek, MaxPageWidth)
            HorizontalPager(
                state = pagerState,
                // All that is left goes after the page: also the last one can come to the front.
                contentPadding = PaddingValues(start = start, end = maxWidth - start - pageWidth),
                pageSpacing = PlazaSpacing.sm,
                key = { slides.value[it].key },
            ) { page ->
                val slide = slides.value[page]
                Slide(slide, onClick = { onIntent(OverviewIntent.SlideClicked(slide.key)) })
            }
        }
        PageMarks(slides.value, current = pagerState.currentPage)
    }
}

/**
 * Brings an account or a card to the front when it is new: the currency decides where it lands, not where the user looks.
 */
@Composable
internal fun ShowNewSlide(pagerState: PagerState, slides: List<OverviewSlide>) {
    val keys = slides.filter { it is OverviewSlide.Account || it is OverviewSlide.Card }.map { it.key }
    var known by rememberSaveable { mutableStateOf(keys) }
    LaunchedEffect(keys) {
        val new = keys.lastOrNull { it !in known }
        known = keys
        if (new != null) pagerState.scrollToPage(slides.indexOfFirst { it.key == new })
    }
}

@Composable
private fun Slide(slide: OverviewSlide, onClick: () -> Unit) {
    when (slide) {
        is OverviewSlide.Account -> AccountSlide(slide, onClick)
        is OverviewSlide.Card -> BankCardView(
            face = slide.face,
            // Two accounts may have the same name, but never the same currency.
            accountName = "${slide.accountName} · ${slide.currencyCode}",
            onClick = onClick,
            onClickLabel = stringResource(Res.string.overview_open_card),
        )
        OverviewSlide.OpenAccount -> AddSlide(
            title = stringResource(Res.string.overview_open_another_account),
            body = stringResource(Res.string.overview_open_another_account_body),
            onClick = onClick,
        )
        OverviewSlide.IssueCard -> AddSlide(
            title = stringResource(Res.string.overview_issue_card),
            body = stringResource(Res.string.overview_issue_card_body),
            onClick = onClick,
        )
    }
}

@Composable
private fun AccountSlide(account: OverviewSlide.Account, onClick: () -> Unit) {
    SlideSurface(
        description = "${account.name}, ${account.balance}, ${account.iban}",
        onClick = onClick,
        onClickLabel = stringResource(Res.string.overview_open_history),
    ) {
        Column {
            Text(
                text = account.name,
                style = PlazaTheme.typography.rowTitle,
                color = PlazaTheme.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = account.currencyCode,
                style = PlazaTheme.typography.caption,
                color = PlazaTheme.colors.textSecondary,
                maxLines = 1,
            )
        }
        Text(
            text = account.balance,
            style = PlazaTheme.typography.amountHero,
            color = PlazaTheme.colors.textPrimary,
            maxLines = 1,
            // Never cut an amount: a long one, or a large system font, gets smaller digits (ADR-010).
            autoSize = TextAutoSize.StepBased(minFontSize = MinBalanceSize, maxFontSize = MaxBalanceSize),
        )
        Text(
            text = account.iban,
            style = PlazaTheme.typography.label,
            color = PlazaTheme.colors.textSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun AddSlide(title: String, body: String, onClick: () -> Unit) {
    SlideSurface(description = "$title, $body", onClick = onClick) {
        TintTile(symbol = "+", tint = PlazaTint.Indigo)
        Column {
            Text(title, style = PlazaTheme.typography.rowTitle, color = PlazaTheme.colors.textPrimary)
            Text(body, style = PlazaTheme.typography.caption, color = PlazaTheme.colors.textSecondary)
        }
    }
}

/** As large as a card, so nothing under the slider moves from page to page. */
@Composable
private fun SlideSurface(
    description: String,
    onClick: () -> Unit,
    onClickLabel: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(CARD_ASPECT_RATIO)
            .clip(RoundedCornerShape(PlazaRadius.xl))
            .background(PlazaTheme.colors.surfaceDefault)
            .clickable(onClickLabel = onClickLabel, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
            }
            .padding(PlazaSpacing.md),
        verticalArrangement = Arrangement.SpaceBetween,
        content = content,
    )
}

/** Round for accounts, a small bar for cards, with a gap between the two groups. The pager itself speaks for them. */
@Composable
private fun PageMarks(slides: List<OverviewSlide>, current: Int) {
    val firstCard = slides.indexOfFirst { it.isOfCards }
    Row(
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.xs, Alignment.CenterHorizontally),
    ) {
        slides.forEachIndexed { index, slide ->
            if (index == firstCard && index > 0) Spacer(Modifier.width(PlazaSpacing.xs))
            val isCard = slide.isOfCards
            val width = when {
                index == current -> 20.dp
                isCard -> 12.dp
                else -> MarkHeight
            }
            Spacer(
                Modifier
                    .width(width)
                    .height(MarkHeight)
                    .clip(if (isCard) RoundedCornerShape(2.dp) else CircleShape)
                    .background(
                        if (index == current) {
                            PlazaTheme.colors.brandPrimary
                        } else {
                            PlazaTheme.colors.textSecondary.copy(alpha = OTHER_MARK_ALPHA)
                        },
                    ),
            )
        }
    }
}

private val OverviewSlide.isOfCards: Boolean get() = this is OverviewSlide.Card || this is OverviewSlide.IssueCard

/** How much of the next page shows. */
private val Peek = 24.dp

/** On a wide screen a card stays the size of a card. */
private val MaxPageWidth = 360.dp
private val MarkHeight = 8.dp
private const val OTHER_MARK_ALPHA = 0.5f
private val MinBalanceSize = 18.sp
private val MaxBalanceSize = 34.sp

@Preview
@Composable
private fun OverviewSliderPreview() {
    val slides = remember {
        mutableStateOf(
            listOf(
                OverviewSlide.Account("a", "Regular account", "UA90 … 6789", "₴ 48 210,50", "UAH"),
                OverviewSlide.OpenAccount,
                OverviewSlide.Card(previewFace, "a", "Regular account", "UAH"),
                OverviewSlide.IssueCard,
            ),
        )
    }
    PlazaTheme(darkTheme = false) {
        OverviewSlider(rememberPagerState { slides.value.size }, slides, PaddingValues(PlazaSpacing.md), onIntent = {})
    }
}
