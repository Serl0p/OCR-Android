package ph.gov.philrice.ocrreader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ph.gov.philrice.ocrreader.ocr.OcrEngineId
import ph.gov.philrice.ocrreader.ocr.TextLine
import ph.gov.philrice.ocrreader.ocr.arrangeLines
import ph.gov.philrice.ocrreader.ocr.clearUnderlineRuns
import ph.gov.philrice.ocrreader.ocr.histogramPercentile
import ph.gov.philrice.ocrreader.ocr.isUnderlinePixel
import ph.gov.philrice.ocrreader.ocr.minimumUnderlineRun
import ph.gov.philrice.ocrreader.ocr.preferRecognition
import ph.gov.philrice.ocrreader.ocr.stretchLuminance
import ph.gov.philrice.ocrreader.ocr.valueTokenCount

class OcrLayoutTest {
    @Test
    fun unknownEngineIdFallsBackToMlKit() {
        assertEquals(OcrEngineId.ML_KIT, OcrEngineId.fromStored(null))
        assertEquals(OcrEngineId.ML_KIT, OcrEngineId.fromStored("nope"))
    }

    @Test
    fun engineIdRoundTripsThroughStorageKey() {
        OcrEngineId.entries.forEach { id ->
            assertEquals(id, OcrEngineId.fromStored(id.storageKey))
        }
    }

    @Test
    fun formValuesStayOnTheSameRowAsLabels() {
        val lines = listOf(
            TextLine("SEED CLASS", 0, 10, 80, 30),
            TextLine("Certified Seed", 120, 12, 240, 28),
            TextLine("Variety", 300, 10, 360, 30),
            TextLine("NSIC Rc160", 400, 11, 500, 29),
            TextLine("Pure Seed (%)", 300, 50, 420, 70),
            TextLine("99.9", 460, 52, 510, 68),
        )
        assertEquals(
            "SEED CLASS  Certified Seed  Variety  NSIC Rc160\nPure Seed (%)  99.9",
            arrangeLines(lines),
        )
    }

    @Test
    fun underlinePixelNeedsLightPaperAboveAndBelow() {
        assertTrue(isUnderlinePixel(above = 210, pixel = 40, below = 200))
        assertFalse(isUnderlinePixel(above = 50, pixel = 40, below = 200))
        assertFalse(isUnderlinePixel(above = 210, pixel = 180, below = 200))
    }

    @Test
    fun longUnderlineRunIsClearedAndShortStrokesStay() {
        val width = 40
        val height = 5
        val gray = IntArray(width * height) { 220 }
        for (x in 0..2) gray[width + x] = 30
        for (x in 0 until width) gray[width * 3 + x] = 30
        clearUnderlineRuns(gray, width, height, minRun = 8)
        assertEquals(30, gray[width])
        assertEquals(255, gray[width * 3 + 10])
        assertTrue(minimumUnderlineRun(1000) >= 32)
    }

    @Test
    fun contrastStretchUsesTheRequestedRange() {
        val histogram = IntArray(256)
        histogram[10] = 5
        histogram[200] = 95
        assertEquals(10, histogramPercentile(histogram, 100, 0.02f))
        assertEquals(255, stretchLuminance(200, 10, 200))
        assertEquals(0, stretchLuminance(10, 10, 200))
    }

    @Test
    fun enhancedPassWinsWhenItRecoversMoreValues() {
        assertEquals(3, valueTokenCount("99.9  0.1  92"))
        assertEquals(
            "Pure Seed (%)  99.9",
            preferRecognition("Pure Seed (%)", "Pure Seed (%)  99.9"),
        )
        assertEquals(
            "A paragraph of ordinary text.",
            preferRecognition("A paragraph of ordinary text.", "A paragraph"),
        )
    }
}
