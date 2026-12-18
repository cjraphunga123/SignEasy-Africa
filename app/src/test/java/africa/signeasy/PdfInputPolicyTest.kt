package africa.signeasy

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfInputPolicyTest {
    @Test
    fun acceptsPdfMagicHeader() {
        assertTrue(PdfInputPolicy.hasPdfHeader("%PDF-1.7".toByteArray(Charsets.US_ASCII)))
    }

    @Test
    fun rejectsNonPdfAndTruncatedHeaders() {
        assertFalse(PdfInputPolicy.hasPdfHeader("hello".toByteArray(Charsets.US_ASCII)))
        assertFalse(PdfInputPolicy.hasPdfHeader("%PD".toByteArray(Charsets.US_ASCII)))
        assertFalse(PdfInputPolicy.hasPdfHeader("%PDF-".toByteArray(Charsets.US_ASCII), 3))
    }

    @Test
    fun enforcesThirtyMegabyteLimitAndAllowsUnknownLengthForStreamingCheck() {
        assertTrue(PdfInputPolicy.isWithinSizeLimit(PdfInputPolicy.MAX_PDF_BYTES))
        assertFalse(PdfInputPolicy.isWithinSizeLimit(PdfInputPolicy.MAX_PDF_BYTES + 1))
        assertTrue(PdfInputPolicy.isWithinSizeLimit(-1))
    }
}
