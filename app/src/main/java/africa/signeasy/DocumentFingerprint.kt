package africa.signeasy

import java.io.InputStream
import java.security.MessageDigest

/**
 * Creates a SHA-256 fingerprint for a document stream.
 *
 * A matching fingerprint only establishes byte-for-byte equality with a
 * trusted reference hash. It is not a digital signature or proof of identity.
 */
object DocumentFingerprint {
    fun sha256(input: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (count > 0) digest.update(buffer, 0, count)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun matches(actual: String, expected: String): Boolean {
        val normalizedActual = actual.filterNot { it.isWhitespace() }.lowercase()
        val normalizedExpected = expected.filterNot { it.isWhitespace() }.lowercase()
        if (!normalizedActual.matches(Regex("[0-9a-f]{64}"))) return false
        if (!normalizedExpected.matches(Regex("[0-9a-f]{64}"))) return false
        return MessageDigest.isEqual(
            normalizedActual.toByteArray(Charsets.US_ASCII),
            normalizedExpected.toByteArray(Charsets.US_ASCII)
        )
    }
}
