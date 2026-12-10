package io.github.patrikstar.plaza

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.patrikstar.plaza.core.designsystem.component.AmountDirection
import io.github.patrikstar.plaza.core.designsystem.component.AmountSize
import io.github.patrikstar.plaza.core.designsystem.component.AmountText
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing

/**
 * Temporary entry point (step 6.3): shows the design system on a sample screen.
 * Replaced by the app shell (app/shell) once navigation exists.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            PlazaTheme {
                DesignSystemSample()
            }
        }
    }
}

@Composable
private fun DesignSystemSample() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PlazaTheme.colors.bgCanvas)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(PlazaSpacing.md),
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.md),
    ) {
        Text("Plaza", style = PlazaTheme.typography.display, color = PlazaTheme.colors.textPrimary)

        PlazaCard(modifier = Modifier.fillMaxWidth()) {
            Text("Total balance", style = PlazaTheme.typography.caption, color = PlazaTheme.colors.textSecondary)
            AmountText(
                formattedAmount = "₴ 12 480,50",
                direction = AmountDirection.Neutral,
                accessibilityLabel = "Total balance 12480 hryvnias 50 kopiyok",
                size = AmountSize.Hero,
            )
        }

        PlazaCard(modifier = Modifier.fillMaxWidth()) {
            Text("Weekend in Lviv", style = PlazaTheme.typography.title)
            ExpenseRow("Olena owes you", "+₴ 350,00", AmountDirection.Positive, "Olena owes you 350 hryvnias")
            ExpenseRow("You owe Taras", "−₴ 120,00", AmountDirection.Negative, "You owe Taras 120 hryvnias")
            ExpenseRow("Dinner, split equally", "₴ 1 111,11", AmountDirection.Neutral, "Dinner 1111 hryvnias 11 kopiyok")
        }

        PlazaButton(text = "Add expense", onClick = {}, modifier = Modifier.fillMaxWidth())
        PlazaButton(text = "Settle up", onClick = {}, style = PlazaButtonStyle.Secondary, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun ExpenseRow(title: String, amount: String, direction: AmountDirection, a11y: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = PlazaTheme.typography.body, color = PlazaTheme.colors.textSecondary)
        AmountText(formattedAmount = amount, direction = direction, accessibilityLabel = a11y)
    }
}
