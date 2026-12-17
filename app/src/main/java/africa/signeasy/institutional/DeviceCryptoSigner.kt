package africa.signeasy.institutional

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.Signature

/**
 * Android Keystore detached payload signature. NOT a PAdES/PDF ByteRange signature
 * and does not itself establish identity, authority, consent, trusted time or legal validity.
 */
class DeviceCryptoSigner(private val alias: String) {
    init { require(alias.isNotBlank()) }
    fun createKeyIfAbsent() {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (store.containsAlias(alias)) return
        val generator = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore")
        generator.initialize(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
            .setAlgorithmParameterSpec(java.security.spec.ECGenParameterSpec("secp256r1"))
            .setDigests(KeyProperties.DIGEST_SHA256).setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true).build())
        generator.generateKeyPair()
    }
    fun sign(payload: ByteArray): ByteArray {
        require(payload.isNotEmpty())
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val key = store.getKey(alias, null) as? java.security.PrivateKey ?: error("Signing key not found. Create and enrol the key first.")
        return Signature.getInstance("SHA256withECDSA").run { initSign(key); update(payload); sign() }
    }
    fun verify(payload: ByteArray, signatureBytes: ByteArray): Boolean {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val certificate = store.getCertificate(alias) ?: return false
        return Signature.getInstance("SHA256withECDSA").run { initVerify(certificate.publicKey); update(payload); verify(signatureBytes) }
    }
}
