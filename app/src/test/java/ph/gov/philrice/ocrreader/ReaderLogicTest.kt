package ph.gov.philrice.ocrreader

import org.junit.Assert.assertEquals
import org.junit.Test
import ph.gov.philrice.ocrreader.data.scanTitle
import ph.gov.philrice.ocrreader.ocr.sampleSizeFor

class ReaderLogicTest {
    @Test
    fun blankTextHasNoTitle() {
        assertEquals("", scanTitle("  \n\t"))
    }

    @Test
    fun titleUsesFirstNonEmptyLine() {
        assertEquals("Rice seed lot", scanTitle("\n  Rice seed lot \nNSIC Rc 222"))
    }

    @Test
    fun longTitleIsTruncatedWithEllipsis() {
        assertEquals("aaaaaaaaa…", scanTitle("a".repeat(100), maxLength = 10))
    }

    @Test
    fun smallImageIsNotSubsampled() {
        assertEquals(1, sampleSizeFor(800, 600, 2048))
    }

    @Test
    fun largeImageUsesPowerOfTwoSample() {
        assertEquals(2, sampleSizeFor(4000, 3000, 2048))
        assertEquals(4, sampleSizeFor(8000, 6000, 2048))
        assertEquals(8, sampleSizeFor(10000, 1000, 2048))
    }

    @Test
    fun invalidDimensionsStayAtOne() {
        assertEquals(1, sampleSizeFor(0, 100, 2048))
        assertEquals(1, sampleSizeFor(-4, -8, 2048))
    }
}
