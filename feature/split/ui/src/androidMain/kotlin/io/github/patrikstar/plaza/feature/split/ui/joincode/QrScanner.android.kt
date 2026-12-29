package io.github.patrikstar.plaza.feature.split.ui.joincode

import androidx.camera.core.ImageAnalysis
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import io.github.patrikstar.plaza.core.camera.CameraLens
import io.github.patrikstar.plaza.core.camera.CameraPreview

@Composable
internal actual fun QrScanner(onCode: (String) -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val currentOnCode by rememberUpdatedState(onCode)
    val analysis = remember { ImageAnalysis.Builder().build() }

    DisposableEffect(analysis) {
        val onlyQrCodes = BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        val scanner = BarcodeScanning.getClient(onlyQrCodes)
        val analyzer = MlKitAnalyzer(
            listOf(scanner),
            ImageAnalysis.COORDINATE_SYSTEM_ORIGINAL,
            context.mainExecutor,
        ) { result -> result.getValue(scanner)?.mapNotNull { it.rawValue }?.forEach { currentOnCode(it) } }
        analysis.setAnalyzer(context.mainExecutor, analyzer)
        onDispose {
            analysis.clearAnalyzer()
            scanner.close()
        }
    }

    CameraPreview(CameraLens.Back, analysis, modifier, ContentScale.Crop)
}
