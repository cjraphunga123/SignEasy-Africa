package africa.signeasy
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val AUTH_BASE = "https://ep-jolly-surf-bh1315k2.neonauth.c-10.eu-central-1.aws.neon.tech/signeasy/auth"
private const val API_BASE = "https://signeasy-africa-api.onrender.com"

class SecureSessionStore(context: Context) {
 private val prefs = context.getSharedPreferences("signeasy_secure_session", Context.MODE_PRIVATE)
 private val alias = "signeasy.session.aes"
 private fun key(): SecretKey {
  val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
  (store.getKey(alias, null) as? SecretKey)?.let { return it }
  val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
  gen.init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setRandomizedEncryptionRequired(true).build())
  return gen.generateKey()
 }
 fun save(value: String) {
  val cipher = Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.ENCRYPT_MODE, key())
  val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
  prefs.edit().putString("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP)).putString("data", Base64.encodeToString(encrypted, Base64.NO_WRAP)).apply()
 }
 fun read(): String? {
  return try {
   val iv = prefs.getString("iv", null) ?: return null
   val data = prefs.getString("data", null) ?: return null
   val cipher = Cipher.getInstance("AES/GCM/NoPadding")
   cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
   String(cipher.doFinal(Base64.decode(data, Base64.NO_WRAP)), Charsets.UTF_8)
  } catch (_: Exception) { clear(); null }
 }
 fun clear() { prefs.edit().clear().apply() }
}

data class OrganisationItem(val id: String, val name: String, val role: String, val status: String)
class InstitutionalApi(context: Context) {
 private val store = SecureSessionStore(context.applicationContext)
 private var cookie: String?
  get() = store.read()
  set(value) { if (value.isNullOrBlank()) store.clear() else store.save(value) }

 private fun request(base: String, path: String, method: String, body: JSONObject? = null, bearer: String? = null): JSONObject {
  val conn = (URL(base.trimEnd('/') + path).openConnection() as HttpURLConnection).apply {
   requestMethod = method; connectTimeout = 15000; readTimeout = 20000
   setRequestProperty("Accept", "application/json")
   if (base == AUTH_BASE) cookie?.let { setRequestProperty("Cookie", it) }
   if (bearer != null) setRequestProperty("Authorization", "Bearer " + bearer)
   if (body != null) { doOutput = true; setRequestProperty("Content-Type", "application/json") }
  }
  try {
   if (body != null) conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
   if (base == AUTH_BASE) {
    val setCookies = conn.headerFields.entries.filter { it.key.equals("Set-Cookie", true) }.flatMap { it.value ?: emptyList() }.mapNotNull { it.substringBefore(';').trim().takeIf(String::isNotBlank) }
    if (setCookies.isNotEmpty()) {
     val merged = cookie.orEmpty().split(';').map(String::trim).filter(String::isNotBlank).associateBy { it.substringBefore('=') }.toMutableMap()
     setCookies.forEach { merged[it.substringBefore('=')] = it }; cookie = merged.values.joinToString("; ")
    }
   }
   val code = conn.responseCode; val stream = if (code in 200..299) conn.inputStream else conn.errorStream
   val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty(); val json = if (raw.isBlank()) JSONObject() else JSONObject(raw)
   if (code !in 200..299) throw IllegalStateException(json.optString("message").ifBlank { json.optString("error") }.ifBlank { "Request failed ($code)" })
   return json
  } finally { conn.disconnect() }
 }
 fun signIn(email: String, password: String): String {
  request(AUTH_BASE, "/sign-in/email", "POST", JSONObject().put("email", email).put("password", password)); return fetchJwt()
 }
 fun signUp(name: String, email: String, password: String) {
  request(AUTH_BASE, "/sign-up/email", "POST", JSONObject().put("name", name).put("email", email).put("password", password))
 }
 fun verifyEmail(email: String, otp: String) {
  request(AUTH_BASE, "/email-otp/verify-email", "POST", JSONObject().put("email", email).put("otp", otp))
 }
 fun fetchJwt(): String {
  val token = request(AUTH_BASE, "/token", "GET").optString("token")
  if (token.isBlank()) throw IllegalStateException("No access token returned. Verify your email if prompted, then sign in.")
  return token
 }
 fun restoreJwt(): String? = try { if (cookie.isNullOrBlank()) null else fetchJwt() } catch (_: Exception) { null }
 fun signOut() { try { request(AUTH_BASE, "/sign-out", "POST", JSONObject()) } catch (_: Exception) {}; store.clear() }
 fun organisations(jwt: String): List<OrganisationItem> {
  val freshJwt = fetchJwt()
  val array: JSONArray = request(API_BASE, "/v1/organisations", "GET", bearer = freshJwt).optJSONArray("organisations") ?: JSONArray()
  return (0 until array.length()).map { i -> val o = array.getJSONObject(i); OrganisationItem(o.optString("id"), o.optString("name"), o.optString("role"), o.optString("status")) }
 }
 fun createOrganisation(jwt: String, name: String): OrganisationItem {
  val freshJwt = fetchJwt()
  val o = request(API_BASE, "/v1/organisations", "POST", JSONObject().put("name", name), freshJwt).getJSONObject("organisation")
  return OrganisationItem(o.optString("id"), o.optString("name"), "owner", o.optString("status"))
 }
}
