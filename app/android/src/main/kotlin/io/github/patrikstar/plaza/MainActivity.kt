package io.github.patrikstar.plaza

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/**
 * Temporary entry point for step 6.1 — proves that the build-logic + AGP 9 + Kotlin 2.4.20 + Compose setup works.
 * Replaced by the shared app shell (app/shell) in a later step.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Edge-to-edge from the very first screen: content draws behind system bars,
        // insets are handled explicitly (safeDrawingPadding below).
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            PlazaPlaceholder()
        }
    }
}

@Composable
private fun PlazaPlaceholder() {
    // Plain dark Material scheme for now; PlazaTheme from core:designsystem replaces it in step 6.3.
    MaterialTheme(colorScheme = darkColorScheme()) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Plaza",
                    style = MaterialTheme.typography.displayMedium,
                )
            }
        }
    }
}
