package ph.gov.philrice.ocrreader.ocr

import android.content.Context
import android.graphics.Bitmap
import com.paddle.ocr.PaddleOCR
import com.paddle.ocr.model.OCRError
import com.paddle.ocr.util.OpenCVUtils
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class PaddleTextEngine(
    context: Context,
    private val unavailableMessage: String,
    private val missingDataMessage: String,
) : OcrTextEngine {
    private val appContext = context.applicationContext
    private val gate = Mutex()
    private var ocr: PaddleOCR? = null
    private var failure: EngineUnavailableException? = null

    override suspend fun readLines(bitmap: Bitmap): List<TextLine> = gate.withLock {
        if (bitmap.isRecycled) {
            throw UnreadableImageException(UnreadableImageException.Reason.Failed)
        }
        val engine = ensure()
        val result = engine.recognize(bitmap)
        result.results.mapNotNull { item ->
            val text = item.text.trim()
            if (text.isEmpty()) return@mapNotNull null
            val left = item.box.points.minOf { it.x }.roundToInt()
            val top = item.box.points.minOf { it.y }.roundToInt()
            val right = item.box.points.maxOf { it.x }.roundToInt()
            val bottom = item.box.points.maxOf { it.y }.roundToInt()
            TextLine(text, left, top, right, bottom)
        }
    }

    override fun close() {
        val current = ocr ?: return
        ocr = null
        runBlocking { current.release() }
    }

    private suspend fun ensure(): PaddleOCR {
        failure?.let { throw it }
        ocr?.let { return it }
        return try {
            if (!OpenCVUtils.init(appContext)) {
                throw EngineUnavailableException(unavailableMessage)
            }
            PaddleOCR.create(appContext).also { ocr = it }
        } catch (error: CancellationException) {
            throw error
        } catch (error: EngineUnavailableException) {
            failure = error
            throw error
        } catch (error: OCRError.ModelNotFound) {
            fail(missingDataMessage, error)
        } catch (error: OCRError.ConfigParseFailed) {
            fail(missingDataMessage, error)
        } catch (error: OCRError) {
            fail(unavailableMessage, error)
        } catch (error: UnsatisfiedLinkError) {
            fail(unavailableMessage, error)
        }
    }

    private fun fail(message: String, error: Throwable): Nothing {
        val wrapped = EngineUnavailableException(message)
        wrapped.initCause(error)
        failure = wrapped
        throw wrapped
    }
}
