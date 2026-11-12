package ph.gov.philrice.ocrreader.ocr

import android.graphics.Bitmap
import java.io.Closeable

internal class EngineUnavailableException(message: String) : Exception(message)

internal interface OcrTextEngine : Closeable {
    suspend fun readLines(bitmap: Bitmap): List<TextLine>
}
