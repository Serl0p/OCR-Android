package ph.gov.philrice.ocrreader.ocr

internal enum class OcrEngineId(val storageKey: String) {
    ML_KIT("ml_kit"),
    TESSERACT("tesseract"),
    PADDLE("paddle"),
    RAPID("rapid"),
    ;

    companion object {
        fun fromStored(value: String?): OcrEngineId {
            return entries.firstOrNull { it.storageKey == value } ?: ML_KIT
        }
    }
}
