package africa.signeasy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun InstitutionalPortal(onClose: () -> Unit) {
 val context = LocalContext.current
 val api = remember { InstitutionalApi(context) }
 val scope = rememberCoroutineScope()
 var email by remember { mutableStateOf("") }
 var password by remember { mutableStateOf("") }
 var name by remember { mutableStateOf("") }
 var orgName by remember { mutableStateOf("") }
 var token by remember { mutableStateOf<String?>(null) }
 var orgs by remember { mutableStateOf<List<OrganisationItem>>(emptyList()) }
 var busy by remember { mutableStateOf(false) }
 var register by remember { mutableStateOf(false) }
 var awaitingVerification by remember { mutableStateOf(false) }
 var otp by remember { mutableStateOf("") }
 var message by remember { mutableStateOf("Sign in to your institutional workspace.") }
 fun load(value: String) { scope.launch {
  busy = true
  try { orgs = withContext(Dispatchers.IO) { api.organisations(value) }; token = value; message = if (orgs.isEmpty()) "Signed in. Create your first organisation." else "Your organisation workspace" }
  catch (e: Exception) { token = null; message = e.message ?: "Could not load dashboard." }
  finally { busy = false }
 } }
 LaunchedEffect(Unit) { busy = true; val restored = withContext(Dispatchers.IO) { api.restoreJwt() }; if (restored != null) load(restored) else busy = false }
 Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
  Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
   Text("Institutional workspace", style = MaterialTheme.typography.titleLarge)
   TextButton(onClick = onClose) { Text("Close") }
  }
  Text(message)
  if (token == null) {
   if (awaitingVerification) {
    OutlinedTextField(otp, { otp = it.filter(Char::isDigit).take(6) }, Modifier.fillMaxWidth(), label = { Text("6-digit email verification code") }, singleLine = true)
    Button(onClick = { scope.launch {
     busy = true
     try {
      withContext(Dispatchers.IO) { api.verifyEmail(email.trim(), otp) }
      val access = withContext(Dispatchers.IO) { api.signIn(email.trim(), password) }
      awaitingVerification = false
      load(access)
     } catch (e: Exception) { message = e.message ?: "Email verification failed. Check the code and try again." }
     finally { busy = false }
    } }, enabled = !busy && otp.length == 6, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Verifying…" else "Verify email and continue") }
    TextButton(onClick = { awaitingVerification = false; otp = "" }) { Text("Back to sign-in") }
   } else {
   if (register) OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Full name") }, singleLine = true)
   OutlinedTextField(email, { email = it }, Modifier.fillMaxWidth(), label = { Text("Email address") }, singleLine = true)
   OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(), label = { Text("Password") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
   Button(onClick = { scope.launch {
    busy = true
    try {
     if (register) {
      withContext(Dispatchers.IO) { api.signUp(name.trim(), email.trim(), password) }
      awaitingVerification = true
      message = "A verification code has been sent to your email. Enter the 6-digit code to continue."
     } else {
      val access = withContext(Dispatchers.IO) { api.signIn(email.trim(), password) }
      load(access)
     }
    } catch (e: Exception) { message = e.message ?: "Authentication failed." }
    finally { busy = false }
   } }, enabled = !busy && email.contains("@") && password.length >= 8 && (!register || name.isNotBlank()), modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Please wait…" else if (register) "Create account" else "Sign in securely") }
   TextButton(onClick = { register = !register }) { Text(if (register) "Already registered? Sign in" else "Create an account") }
   Text("Session cookies are encrypted using Android Keystore. Passwords are never saved.", style = MaterialTheme.typography.bodySmall)
   }
  } else {
   OutlinedTextField(orgName, { orgName = it }, Modifier.fillMaxWidth(), label = { Text("New organisation name") }, singleLine = true)
   Button(onClick = { val activeToken = token ?: return@Button; scope.launch {
    busy = true
    try { val created = withContext(Dispatchers.IO) { api.createOrganisation(activeToken, orgName.trim()) }; orgs = listOf(created) + orgs; orgName = ""; message = "Organisation created. Your role is owner." }
    catch (e: Exception) { message = e.message ?: "Could not create organisation." }
    finally { busy = false }
   } }, enabled = !busy && orgName.trim().length >= 2, modifier = Modifier.fillMaxWidth()) { Text("Create organisation") }
   Text("Your organisations", style = MaterialTheme.typography.titleMedium)
   if (orgs.isEmpty()) Text("No organisation memberships yet.")
   LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    items(orgs, key = { it.id }) { item ->
     Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp)) {
      Text(item.name, style = MaterialTheme.typography.titleMedium)
      Text("Role: " + item.role + " • Status: " + item.status, style = MaterialTheme.typography.bodySmall)
     } }
    }
   }
   OutlinedButton(onClick = { scope.launch {
    busy = true; withContext(Dispatchers.IO) { api.signOut() }; token = null; orgs = emptyList(); password = ""; busy = false; message = "You have been signed out."
   } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Sign out") }
  }
 }
}
