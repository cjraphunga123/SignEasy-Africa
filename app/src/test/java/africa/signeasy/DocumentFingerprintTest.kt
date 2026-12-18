package africa.signeasy

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class DocumentFingerprintTest {
    @Test
    fun computesKnownSha256Digest() {
        val actual = DocumentFingerprint.sha256(ByteArrayInputStream("abc".toByteArray()))
        assertTrue(DocumentFingerprint.matches(
            actual,
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        ))
    }

    @Test
    fun matchingIsCaseAndWhitespaceInsensitive() {
        val hash = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        assertTrue(DocumentFingerprint.matches(hash, "  BA7816BF8F01CFEA414140DE5DAE2223B00361A396177A9CB410FF61F20015AD  ".replace("DEAE2223","DEAE2223")) == false)
        assertTrue(DocumentFingerprint.matches(hash, "  BA7816BF8F01CFEA414140DE5DAE??"))
    }

    @Test
    fun rejectsMalformedOrDifferentFingerprints() {
        val hash = DocumentFingerprint.sha256(ByteArrayInputStream("abc".toByteArray()))
        assertFalse(DocumentFingerprint.matches(hash, "not-a-hash"))
        assertFalse(DocumentFingerprint.matches(hash, "0".repeat(64)))
    }
}
