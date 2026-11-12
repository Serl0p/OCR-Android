package ph.gov.philrice.ocrreader.ocr

import android.content.Context
import android.graphics.Bitmap
import com.benjaminwan.ocrlibrary.OcrEngine
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal class RapidTextEngine(
    context: Context,
    private val unavailableMessage: String,
    private val missingDataMessage: String,
) : OcrTextEngine {
    private val appContext = context.applicationContext
    private val gate = Mutex()
    private var engine: OcrEngine? = null
    private var ready = false
    private var failure: EngineUnavailableException? = null

    override suspend fun readLines(bitmap: Bitmap): List<TextLine> = gate.withLock {
        if (bitmap.isRecycled) {
            throw UnreadableImageException(UnreadableImageException.Reason.Failed)
        }
        withContext(Dispatchers.IO) {
            val rapid = ensure()
            try {
                val result = rapid.detect(
                    bmp = bitmap,
                    scaleUp = true,
                    maxSideLen = 960,
                    padding = 50,
                    boxScoreThresh = 0.5f,
                    boxThresh = 0.3f,
                    unClipRatio = 1.6f,
                    doCls = true,
                    mostCls = true,
                )
                try {
                    result.detResults.zip(result.recResults).mapNotNull { (box, line) ->
                        val text = line.text.trim()
                        if (text.isEmpty() || box.points.isEmpty()) {
                            null
                        } else {
                            TextLine(
                                text = text,
                                left = box.points.minOf { it.x },
                                top = box.points.minOf { it.y },
                                right = box.points.maxOf { it.x },
                                bottom = box.points.maxOf { it.y },
                            )
                        }
                    }
                } finally {
                    if (!result.boxImage.isRecycled) result.boxImage.recycle()
                }.also { ready = true }
            } catch (error: CancellationException) {
                throw error
            } catch (error: EngineUnavailableException) {
                throw error
            } catch (error: IOException) {
                if (ready) throw error else fail(missingDataMessage, error)
            } catch (error: UnsatisfiedLinkError) {
                if (ready) throw error else fail(unavailableMessage, error)
            }
        }
    }

    override fun close() {
        engine?.close()
        engine = null
    }

    private fun ensure(): OcrEngine {
        failure?.let { throw it }
        engine?.let { return it }
        return try {
            OcrEngine(appContext).also { engine = it }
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
