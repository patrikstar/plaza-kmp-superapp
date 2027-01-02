package io.github.patrikstar.plaza

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import org.junit.After
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.stopKoin
import org.robolectric.RobolectricTestRunner

/**
 * The main flows through the real app: its activity, its Koin graph, navigation and database (ADR-049). They run in the
 * demo (ADR-040), so they need no server and no network.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class MainFlowsTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun openTheDemo() {
        click(hasText("View demo"))
        waitFor(hasText("Transfer"))
    }

    /** Robolectric makes a new Application for every test, and each one starts Koin. */
    @After
    fun stopTheGraph() = stopKoin()

    @Test
    fun aTransferShowsOnTheAccount() {
        click(hasText("Transfer"))
        type("Amount", "10")
        click(hasText("Send") and isInSheet)

        waitFor(hasContentDescription("Today", substring = true) and hasContentDescription("−€10.00", substring = true))
    }

    @Test
    fun aNewExpenseShowsInItsGroup() {
        click(hasText("Split"))
        click(hasText("Weekend in Vienna", substring = true))
        click(hasText("Add expense"))
        type("Title", "Boat trip")
        type("Amount", "45")
        click(hasText("Save"))

        waitFor(hasScrollToNodeAction())
        compose.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasContentDescription("Boat trip, Paid by you, €45.00"))
        compose.onNode(hasContentDescription("Boat trip, Paid by you, €45.00")).assertIsDisplayed()
    }

    /** The demo's friend asks to join their group (ADR-053). */
    @Test
    fun anInvitationIsAcceptedAndTheGroupIsLeft() {
        click(hasText("Split"))
        waitFor(hasText("Andrii invites you to the group"))
        click(hasText("Join"))
        compose.waitUntilDoesNotExist(hasText("Join"), TIMEOUT_MILLIS)

        click(hasText("Ski trip to Bukovel", substring = true))
        waitFor(hasText("Add expense"))
        val leave = hasText("Leave group")
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(leave)
        click(leave)
        waitFor(hasText("You still owe the group", substring = true))
        click(hasText("Leave"))

        waitFor(hasText("Weekend in Vienna", substring = true))
        compose.waitUntilDoesNotExist(hasText("Ski trip to Bukovel", substring = true), TIMEOUT_MILLIS)
    }

    /** The demo's Marta scans the code a little later (ADR-053). */
    @Test
    fun aGroupShowsItsQrCodeAndTurnsItOff() {
        click(hasText("Split"))
        click(hasText("Weekend in Vienna", substring = true))
        waitFor(hasText("Add expense"))
        val showCode = hasText("QR code")
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(showCode)
        click(showCode)

        waitFor(hasContentDescription("QR code of the group Weekend in Vienna"))
        click(hasText("Turn off QR codes"))
        click(hasText("Turn off"))

        waitFor(hasText("Add expense"))
    }

    /** From the bank to Split and back: the payment knows its group then (ADR-054). */
    @Test
    fun aCardPaymentIsSplitWithAGroup() {
        val cardPayment = hasContentDescription("Card ", substring = true) and
            hasContentDescription("−€", substring = true)
        click(hasContentDescription("Currency account, €", substring = true))
        click(cardPayment)
        click(hasText("Split with a group"))
        click(hasText("Weekend in Vienna", substring = true) and isInSheet)
        waitFor(hasText("Paid from your account", substring = true))
        click(hasText("Save"))

        click(hasContentDescription("In Split", substring = true))
        waitFor(hasText("Weekend in Vienna", substring = true) and isInSheet)
        click(hasText("Open the group"))
        waitFor(hasText("Add expense"))
    }

    /**
     * Savings go first: their money comes to the account (ADR-055). Then the "+" moves up to the page of the closed last
     * account, and the slider must not stop there.
     */
    @Test
    fun closingTheLastAccountShowsTheOneBeforeIt() {
        val hryvnias = hasContentDescription("Regular account, UAH", substring = true)
        val savings = hasContentDescription("Savings, 10% a year", substring = true)
        val overview = hasScrollToNodeAction() and hasAnyDescendant(hasText("Split"))
        waitFor(overview)
        compose.onAllNodes(overview).onFirst().performScrollToNode(savings)
        click(savings)
        click(hasText("Close account"))
        waitFor(hasText("Regular account", substring = true) and isInSheet)
        click(hasText("Close"))
        waitFor(overview)
        compose.waitUntilDoesNotExist(savings, TIMEOUT_MILLIS)
        // The loan is paid from the account, too.
        val loan = hasContentDescription("Loan, UAH", substring = true)
        compose.onAllNodes(overview).onFirst().performScrollToNode(loan)
        click(loan)
        click(hasText("Pay off early"))
        click(hasText("Pay off"))
        waitFor(hasText("Repaid on", substring = true))
        click(hasContentDescription("Back"))
        waitFor(overview)
        compose.onAllNodes(
            overview,
        ).onFirst().performScrollToNode(hasContentDescription("Currency account, €", substring = true))
        swipeSlider(from = "Currency account, €")
        swipeSlider(from = "Currency account, $")
        waitFor(hasText("Recent on Regular account"))
        val balance = compose.onNode(
            hryvnias,
        ).fetchSemanticsNode().config[SemanticsProperties.ContentDescription].first()
            .substringAfter("UAH").substringBefore(", UA").replace(",", "")

        click(hasText("Transfer"))
        type("Amount", balance)
        click(hasText("Send") and isInSheet)
        click(hasContentDescription("Regular account, UAH0.00", substring = true))
        click(hasText("Close account"))
        click(hasText("Close"))

        waitFor(hasContentDescription("Open another account", substring = true))
        waitFor(hasText("Recent on Currency account"))
    }

    @Test
    fun anApplicationBecomesALoan() {
        val overview = hasScrollToNodeAction() and hasAnyDescendant(hasText("Split"))
        val getLoan = hasContentDescription("Get a loan", substring = true)
        waitFor(overview)
        compose.onAllNodes(overview).onFirst().performScrollToNode(getLoan)
        click(getLoan)
        // There is a loan in hryvnias already.
        click(hasText("EUR"))
        type("How much you need", "1000")
        type("Income a month", "3000")
        waitFor(hasText("Employed"))
        compose.onNode(hasText("Employed")).performScrollTo().performClick()
        click(hasText("Send the application"))
        waitFor(hasText("The bank is deciding"))
        click(hasText("Open the loan"))
        waitFor(hasContentDescription("Left to pay back €1,000.00"))
        click(hasContentDescription("Back"))
        waitFor(overview)
        compose.onAllNodes(overview).onFirst()
            .performScrollToNode(hasContentDescription("Loan, €1,000.00", substring = true))
    }

    /** The card pays for Netflix. */
    @Test
    fun aClosedCardLeavesTheSliderAndItsSubscriptionAsksForAnother() {
        val euroCard = hasContentDescription("Pays from Currency account · EUR", substring = true)
        swipeSlider(from = "Currency account, €")
        swipeSlider(from = "Currency account, $")
        waitFor(hasText("Recent on Regular account"))
        swipeSlider(from = "Regular account, UAH")
        click(euroCard)
        waitFor(hasText("Close card"))
        compose.onNode(hasText("Close card")).performScrollTo().performClick()
        click(hasText("Close"))

        waitFor(hasText("Transfer"))
        compose.waitUntilDoesNotExist(euroCard, TIMEOUT_MILLIS)
        openMiniApp("Subscriptions")
        waitFor(
            hasContentDescription("Netflix", substring = true) and
                hasContentDescription("The card is gone, choose another one", substring = true),
        )
    }

    @Test
    fun aListingIsFoundAndOpened() {
        click(hasText("Marketplace"))
        waitFor(hasText("City bike, 28 inch"))
        click(hasContentDescription("Search listings"))
        compose.onNode(hasSetTextAction()).performTextInput("lamp")
        compose.waitUntilDoesNotExist(hasText("City bike, 28 inch"), TIMEOUT_MILLIS)
        click(hasText("Desk lamp"))

        waitFor(hasText("Warm light", substring = true))
        waitFor(hasText("Seller"))
        compose.onNode(hasText("Take down the listing")).assertDoesNotExist()
    }

    @Test
    fun aSellerIsWrittenToAndAnswers() {
        click(hasText("Marketplace"))
        click(hasText("City bike, 28 inch"))
        click(hasText("Write"))
        waitFor(hasSetTextAction() and hasText("Hello! Is “City bike, 28 inch” still for sale?"))
        click(hasContentDescription("Send"))

        waitFor(hasContentDescription("Hi! Yes, it’s still for sale", substring = true))
    }

    @Test
    fun myListingIsTakenDown() {
        click(hasText("Marketplace"))
        click(hasContentDescription("My listings"))
        click(hasText("Film camera"))
        waitFor(hasText("Take down the listing"))
        compose.onNode(hasText("Take down the listing")).performScrollTo().performClick()
        click(hasText("Take down"))

        compose.waitUntilDoesNotExist(hasText("Film camera"), TIMEOUT_MILLIS)
        waitFor(hasText("Two-seat sofa"))
    }

    @Test
    fun aPurchaseIsPaidHandedOverAndConfirmed() {
        click(hasText("Marketplace"))
        click(hasText("City bike, 28 inch"))
        click(hasText("Buy"))
        click(hasText("Continue to payment"))
        waitFor(hasText("Plaza holds the money", substring = true))
        click(hasText("Pay") and isInSheet)
        waitFor(hasText("Paid"))

        // The seller of the demo needs a few seconds.
        compose.waitUntilAtLeastOneExists(hasText("I have it"), 2 * TIMEOUT_MILLIS)
        click(hasText("I have it"))
        click(hasText("Pay"))
        waitFor(hasText("Completed"))
    }

    @Test
    fun aPurchaseComesToAParcelLocker() {
        click(hasText("Marketplace"))
        click(hasText("City bike, 28 inch"))
        click(hasText("Buy"))
        click(hasText("Parcel locker"))
        click(hasText("Lviv, Svobody Avenue 28"))
        click(hasText("Continue to payment"))
        waitFor(hasText("Plaza holds the money", substring = true))
        click(hasText("Pay") and isInSheet)
        waitFor(hasText("To locker LVI01", substring = true))

        // The seller and the couriers of the demo need a few seconds each.
        compose.waitUntilAtLeastOneExists(hasText("Open the locker"), 4 * TIMEOUT_MILLIS)
        click(hasText("Open the locker"))
        waitFor(hasText("I have it"))
    }

    @Test
    fun aSubscriptionIsAddedPaidFromACardAndRemoved() {
        openMiniApp("Subscriptions")
        waitFor(hasText("Soon"))
        waitFor(hasContentDescription("Netflix, €9.99 per month, next payment: Tomorrow, by card"))
        click(hasText("Add subscription"))
        compose.onNode(hasSetTextAction()).performTextInput("strava")
        compose.waitUntilDoesNotExist(hasText("Netflix"), TIMEOUT_MILLIS)
        click(hasText("Strava"))
        type("Amount", "7.99")
        compose.onAllNodes(hasText("••••", substring = true)).onFirst().performScrollTo().performClick()
        click(hasText("Add"))

        val strava = hasContentDescription("Strava", substring = true)
        val isDueToday = hasContentDescription("Today", substring = true)
        waitFor(strava and hasContentDescription("by card", substring = true))
        // The card is charged in a moment, and the next payment is in a month.
        compose.waitUntilDoesNotExist(strava and isDueToday, TIMEOUT_MILLIS)
        click(strava)
        // The cards come a moment later and push the button down.
        waitFor(hasText("••••", substring = true))
        // To the very end: scrolling only to the button leaves it under Save.
        val form = hasScrollAction() and hasAnyDescendant(hasText("Remove subscription"))
        compose.onNode(form).performTouchInput { swipeUp() }
        click(hasText("Remove subscription"))
        click(hasText("Remove"))
        waitFor(hasText("Soon"))
        compose.waitUntilDoesNotExist(strava, TIMEOUT_MILLIS)
    }

    /** The seat comes from the list: a plan is a drawing (ADR-056). */
    @Test
    fun aTrainTicketIsBoughtAndGivenBack() {
        openMiniApp("Tickets")
        chooseCity("From", "Kyiv")
        chooseCity("To", "Lviv")
        click(hasText("Tomorrow"))
        click(hasText("Find trains"))
        click(hasContentDescription("From Kyiv to Lviv", substring = true))
        click(hasText("List"))
        click(hasText("Seat ", substring = true) and isToggleable())
        click(hasText("Continue", substring = true))
        waitFor(hasText("Pay within", substring = true))
        click(hasText("Pay ", substring = true))

        waitFor(hasContentDescription("QR code of the ticket", substring = true))
        compose.onNode(hasText("Return the tickets")).performScrollTo()
        click(hasText("Return the tickets"))
        click(hasText("Return"))
        waitFor(hasText("The tickets were returned", substring = true))
    }

    @Test
    fun aFilmTicketIsBought() {
        openMiniApp("Tickets")
        click(hasText("Cinema"))
        click(hasText("Snow Above the Clouds"))
        click(hasText("Tomorrow"))
        click(hasText("Hall ", substring = true))
        val hall = hasContentDescription("Plan of hall", substring = true)
        waitFor(hall and hasAnySibling(hasText("Zoom in to choose")))
        compose.onNode(hall).performTouchInput {
            val (near, far) = Offset(10f, 0f) to Offset(150f, 0f)
            pinch(center - near, center - far, center + near, center + far)
        }
        waitFor(hasText("Show the whole hall"))
        click(hasText("List"))
        click(hasText("Row ", substring = true) and isToggleable())
        click(hasText("Continue", substring = true))
        waitFor(hasText("Pay within", substring = true))
        click(hasText("Pay ", substring = true))

        waitFor(hasContentDescription("QR code of the ticket: row", substring = true))
        waitFor(hasText("Show the code at the entrance to the hall."))
    }

    private fun chooseCity(label: String, name: String) {
        click(hasText(label))
        val city = hasText(name) and isInSheet
        waitFor(city)
        compose.onNode(city).performScrollTo()
        click(city)
        compose.waitUntilDoesNotExist(isInSheet, TIMEOUT_MILLIS)
    }

    /** The last icons are off the screen until the row is scrolled. */
    private fun openMiniApp(title: String) {
        val row = hasScrollToNodeAction() and hasAnyDescendant(hasText("Split"))
        waitFor(row)
        compose.onAllNodes(row).onLast().performScrollToNode(hasText(title))
        click(hasText(title))
    }

    private fun swipeSlider(from: String) {
        val slide = hasContentDescription(from, substring = true)
        waitFor(slide)
        compose.onNode(slide).performTouchInput { swipeLeft() }
    }

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntilAtLeastOneExists(matcher, TIMEOUT_MILLIS)

    private fun click(matcher: SemanticsMatcher) {
        waitFor(matcher and hasClickAction())
        compose.onAllNodes(matcher and hasClickAction()).onFirst().performClick()
    }

    private fun type(label: String, text: String) {
        val field = hasText(label) and hasSetTextAction()
        waitFor(field)
        compose.onNode(field).performTextInput(text)
    }

    private companion object {
        /** Data comes from real background threads. */
        const val TIMEOUT_MILLIS = 10_000L

        val isInSheet = hasAnyAncestor(isDialog())

        @BeforeClass
        @JvmStatic
        fun installKeyStore() = InMemoryAndroidKeyStore.install()
    }
}
