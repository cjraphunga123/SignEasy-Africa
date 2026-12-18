package africa.signeasy

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class DocumentFingerprintTest {
    private val abcSha256 = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"

    @Test
    fun computesKnownSha256Digest() {
        val actual = DocumentFingerprint.sha256(ByteArrayInputStream("abc".toByteArray()))
        assertTrue(DocumentFingerprint.matches(actual, abcSha256))
    }

    @Test
    fun matchingIsCaseAndWhitespaceInsensitive() {
        assertTrue(DocumentFingerprint.matches(abcSha256, "  ${abcSha256.uppercase()}  "))
    }

    @Test
    fun rejectsMalformedOrDifferentFingerprints() {
        val actual = DocumentFingerprint.sha256(ByteArrayInputStream("abc".toByteArray()))
        assertFalse(DocumentFingerprint.matches(actual, "not-a-hash"))
        assertFalse(DocumentFingerprint.matches(actual, "0".repeat(64)))
    }
}
