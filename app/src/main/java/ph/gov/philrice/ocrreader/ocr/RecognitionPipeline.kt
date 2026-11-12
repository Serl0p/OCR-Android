package ph.gov.philrice.ocrreader.ocr

import android.content.Context
import android.graphics.Bitmap
import java.io.Closeable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ph.gov.philrice.ocrreader.R

internal class RecognitionPipeline(context: Context) : Closeable {
    private val preferences = EnginePreferences(context)
    private val mlKit = MlKitTextEngine()
    private val tesseract = TesseractTextEngine(
        context = context,
        unavailableMessage = context.getString(R.string.engine_tesseract_failed),
        missingDataMessage = context.getString(R.string.engine_tesseract_missing),
    )
    private val paddle = PaddleTextEngine(
        context = context,
        unavailableMessage = context.getString(R.string.engine_paddle_failed),
        missingDataMessage = context.getString(R.string.engine_paddle_missing),
    )
    private val rapid = RapidTextEngine(
        context = context,
        unavailableMessage = context.getString(R.string.engine_rapid_failed),
        missingDataMessage = context.getString(R.string.engine_rapid_missing),
    )

    fun selected(): OcrEngineId = preferences.read()

    fun select(id: OcrEngineId) {
        preferences.write(id)
    }

    fun detail(id: OcrEngineId): String? {
        return when (id) {
            OcrEngineId.ML_KIT, OcrEngineId.TESSERACT, OcrEngineId.PADDLE, OcrEngineId.RAPID -> null
        }
    }

    suspend fun recognize(bitmap: Bitmap, engineId: OcrEngineId): String = withContext(Dispatchers.IO) {
        val engine = engineFor(engineId)
        val enhanced = try {
            val copy = DocumentEnhancer.enhance(bitmap)
            if (copy === bitmap) null else copy
        } catch (_: OutOfMemoryError) {
            null
        }
        try {
            val enhancedText = enhanced?.let { read(engine, it) }
            val originalText = read(engine, bitmap)
            if (enhancedText == null) originalText else preferRecognition(originalText, enhancedText)
        } finally {
            if (enhanced != null && !enhanced.isRecycled) enhanced.recycle()
        }
    }

    override fun close() {
        mlKit.close()
        tesseract.close()
        paddle.close()
        rapid.close()
    }

    private suspend fun read(engine: OcrTextEngine, bitmap: Bitmap): String {
        val lines = engine.readLines(bitmap)
        return arrangeLines(lines).ifBlank {
            lines.joinToString("\n") { it.text.trim() }.trim()
        }
    }

    private fun engineFor(id: OcrEngineId): OcrTextEngine {
        return when (id) {
            OcrEngineId.ML_KIT -> mlKit
            OcrEngineId.TESSERACT -> tesseract
            OcrEngineId.PADDLE -> paddle
            OcrEngineId.RAPID -> rapid
        }
    }
}
