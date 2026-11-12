package ph.gov.philrice.ocrreader

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import ph.gov.philrice.ocrreader.ocr.BitmapLoader

@RunWith(AndroidJUnit4::class)
class BitmapLoadDeviceTest {
    @Test
    fun loadsAWideJpegFromAFileUri() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val bitmap = Bitmap.createBitmap(900, 220, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply {
            drawColor(Color.WHITE)
            drawText(
                "Certified Seed",
                40f,
                130f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 72f
                },
            )
        }
        val file = File(context.cacheDir, "bitmap-load-test.jpg")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        bitmap.recycle()

        val loaded = BitmapLoader.load(context, Uri.fromFile(file))
        try {
            assertTrue(loaded.width > loaded.height)
            assertTrue(loaded.width <= 2048)
        } finally {
            loaded.recycle()
            file.delete()
        }
    }
}
