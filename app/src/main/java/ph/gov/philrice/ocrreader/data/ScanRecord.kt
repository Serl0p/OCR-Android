package ph.gov.philrice.ocrreader.data

data class ScanRecord(
    val id: String,
    val createdAtEpochMillis: Long,
    val text: String,
    val persisted: Boolean = true,
)
