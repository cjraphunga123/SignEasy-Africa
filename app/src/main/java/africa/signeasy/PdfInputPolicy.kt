package africa.signeasy

object PdfInputPolicy {
    const val MAX_PDF_BYTES: Long = 30L * 1024L * 1024L
    private val PDF_MAGIC = "%PDF-".toByteArray(Charsets.US_ASCII)

    fun hasPdfHeader(bytes: ByteArray, bytesRead: Int = bytes.size): Boolean {
        if (bytesRead < PDF_MAGIC.size || bytes.size < PDF_MAGIC.size) return false
        return PDF_MAGIC.indices.all { bytes[it] == PDF_MAGIC[it] }
    }

    fun isWithinSizeLimit(sizeBytes: Long): Boolean =
        sizeBytes < 0L || sizeBytes <= MAX_PDF_BYTES
}
