package ph.gov.philrice.ocrreader

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.benjaminwan.ocrlibrary.OcrEngine
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RapidOcrDeviceTest {
    @Test
    fun readsTextDrawnOnAWidePage() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val bitmap = Bitmap.createBitmap(900, 220, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 72f
            typeface = Typeface.DEFAULT_BOLD
        }
        canvas.drawText("Certified Seed", 40f, 130f, paint)

        val engine = OcrEngine(context)
        try {
            val result = engine.detect(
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
            assertTrue(result.text, result.text.contains("Seed", ignoreCase = true))
        } finally {
            engine.close()
            bitmap.recycle()
        }
    }
}
