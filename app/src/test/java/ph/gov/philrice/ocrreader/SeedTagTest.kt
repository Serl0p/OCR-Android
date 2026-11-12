package ph.gov.philrice.ocrreader

import org.junit.Assert.assertEquals
import org.junit.Test
import ph.gov.philrice.ocrreader.ocr.SeedField
import ph.gov.philrice.ocrreader.ocr.parseSeedTag
import ph.gov.philrice.ocrreader.ocr.toStoredText

class SeedTagTest {
    @Test
    fun seedTagLinesFillTheForm() {
        val tag = parseSeedTag(
            """
            SEED CLASS  Certified Seed  Variety  NSIC Rc160
            Laboratory No.  RSC-119448  Lot No.  LP-1
            Seed Grower:  Ms. Librada S. Perez  Pure Seed (%)  99.9
            Address:  Delgalo Ext. Cabanatuan City, Nueva Ecija  Inert Matter (%)  0.1
            Other Varieties  Weed Seed (%)  0.0
            grains per 500 g (No.)  1  Other Crop Seed (%)  0.0
            Germination (%)  92  Moisture Content (%)  9.9
            Date Test Completed  October 24, 2019  Date Harvested  September 24, 2019
            Seed Inspector  Mr. Virgilio M. Bautista
            20 kg
            """.trimIndent(),
        )

        assertEquals("Certified Seed", tag.value(SeedField.SEED_CLASS))
        assertEquals("NSIC Rc160", tag.value(SeedField.VARIETY))
        assertEquals("RSC-119448", tag.value(SeedField.LABORATORY_NO))
        assertEquals("LP-1", tag.value(SeedField.LOT_NO))
        assertEquals("Ms. Librada S. Perez", tag.value(SeedField.SEED_GROWER))
        assertEquals("Delgalo Ext. Cabanatuan City, Nueva Ecija", tag.value(SeedField.ADDRESS))
        assertEquals("99.9", tag.value(SeedField.PURE_SEED))
        assertEquals("0.1", tag.value(SeedField.INERT_MATTER))
        assertEquals("1", tag.value(SeedField.OTHER_VARIETIES))
        assertEquals("0.0", tag.value(SeedField.WEED_SEED))
        assertEquals("0.0", tag.value(SeedField.OTHER_CROP_SEED))
        assertEquals("92", tag.value(SeedField.GERMINATION))
        assertEquals("9.9", tag.value(SeedField.MOISTURE))
        assertEquals("October 24, 2019", tag.value(SeedField.DATE_TEST_COMPLETED))
        assertEquals("September 24, 2019", tag.value(SeedField.DATE_HARVESTED))
        assertEquals("Mr. Virgilio M. Bautista", tag.value(SeedField.SEED_INSPECTOR))
        assertEquals("20 kg", tag.value(SeedField.WEIGHT))
        assertEquals(tag.values, parseSeedTag(tag.toStoredText()).values)
    }

    @Test
    fun ordinaryTextDoesNotBecomeASeedTag() {
        val tag = parseSeedTag("A paragraph of ordinary text about the weather.")
        assertEquals(0, tag.filledCount)
    }
}
