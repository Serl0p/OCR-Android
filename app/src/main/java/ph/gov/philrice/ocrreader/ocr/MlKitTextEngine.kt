package ph.gov.philrice.ocrreader.ocr

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import ph.gov.philrice.ocrreader.util.awaitResult

internal class MlKitTextEngine : OcrTextEngine {
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    override suspend fun readLines(bitmap: Bitmap): List<TextLine> {
        if (bitmap.isRecycled) {
            throw UnreadableImageException(UnreadableImageException.Reason.Failed)
        }
        val result = recognizer.process(InputImage.fromBitmap(bitmap, 0)).awaitResult()
        val lines = result.textBlocks.flatMap { block ->
            block.lines.mapNotNull { line ->
                val box = line.boundingBox ?: return@mapNotNull null
                TextLine(line.text, box.left, box.top, box.right, box.bottom)
            }
        }
        if (lines.isNotEmpty()) return lines
        val fallback = result.text.trim()
        return if (fallback.isEmpty()) emptyList() else listOf(TextLine(fallback, 0, 0, bitmap.width, bitmap.height))
    }

    override fun close() {
        recognizer.close()
    }
}
