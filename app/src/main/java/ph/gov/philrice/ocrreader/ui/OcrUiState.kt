package ph.gov.philrice.ocrreader.ui

import android.graphics.Bitmap
import ph.gov.philrice.ocrreader.data.ScanRecord
import ph.gov.philrice.ocrreader.ocr.OcrEngineId
import ph.gov.philrice.ocrreader.ocr.SeedTag

internal enum class AppScreen { Home, Camera, Result, Form }

internal data class OcrUiState(
    val screen: AppScreen = AppScreen.Home,
    val history: List<ScanRecord> = emptyList(),
    val current: ScanRecord? = null,
    val preview: Bitmap? = null,
    val busy: Boolean = false,
    val error: String? = null,
    val engine: OcrEngineId = OcrEngineId.ML_KIT,
    val engineDetail: String? = null,
    val seedTag: SeedTag = SeedTag(),
)
