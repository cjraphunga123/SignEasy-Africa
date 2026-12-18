package africa.signeasy

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.view.MotionEvent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PDFBoxResourceLoader.init(applicationContext)
        setContent {
            MaterialTheme {
                var pad by remember { mutableStateOf<SignatureView?>(null) }
                var pdfView by remember { mutableStateOf<PdfSigningView?>(null) }
                var uri by remember { mutableStateOf<Uri?>(null) }
                var fileName by remember { mutableStateOf("No document selected") }
                var page by remember { mutableIntStateOf(0) }
                var pageCount by remember { mutableIntStateOf(0) }
                var placementCount by remember { mutableIntStateOf(0) }
                var signature by remember { mutableStateOf<Bitmap?>(null) }
                var signatureWidth by remember { mutableFloatStateOf(0.28f) }
                var signerName by remember { mutableStateOf("") }
                var signingDate by remember { mutableStateOf(java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault()).format(java.util.Date())) }
                var status by remember { mutableStateOf("Choose a PDF or download one using its link.") }
                var pdfUrl by remember { mutableStateOf("") }
                var downloading by remember { mutableStateOf(false) }
                val scope = rememberCoroutineScope()
                var verificationUri by remember { mutableStateOf<Uri?>(null) }
                var verificationHash by remember { mutableStateOf("") }
                var expectedHash by remember { mutableStateOf("") }
                var verificationStatus by remember { mutableStateOf("Select a PDF to calculate its SHA-256 fingerprint.") }
                val verifyPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
                    if (picked != null) {
                        try {
                            validatePdfUri(picked)
                            verificationUri = picked
                            expectedHash = ""
                            verificationStatus = "Calculating document fingerprint…"
                        } catch (e: Exception) {
                            verificationHash = ""
                            verificationStatus = "This file cannot be verified: ${e.localizedMessage}"
                            return@rememberLauncherForActivityResult
                        }
                        scope.launch {
                            try {
                                verificationHash = withContext(Dispatchers.IO) {
                                    contentResolver.openInputStream(picked)?.use { DocumentFingerprint.sha256(it) }
                                        ?: error("Cannot read selected PDF")
                                }
                                verificationStatus = "Fingerprint calculated. Save it somewhere trusted before sharing the document."
                            } catch (e: Exception) {
                                verificationHash = ""
                                verificationStatus = "Could not verify file: ${e.localizedMessage}"
                            }
                        }
                    }
                }
                var pendingSignedFile by remember { mutableStateOf<File?>(null) }
                var screen by remember { mutableStateOf("download") }
                val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { destination ->
                    val source = pendingSignedFile
                    if (destination != null && source != null) {
                        try {
                            contentResolver.openOutputStream(destination)?.use { output -> source.inputStream().use { it.copyTo(output) } }
                            status = "Signed PDF saved successfully."
                        } catch (e: Exception) { status = "Could not save PDF: ${e.localizedMessage}" }
                    }
                }

                val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
                    if (picked != null) {
                        try {
                            validatePdfUri(picked)
                            contentResolver.takePersistableUriPermission(picked, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        } catch (e: Exception) {
                            status = "Cannot open this PDF: ${e.localizedMessage}"
                            return@rememberLauncherForActivityResult
                        }
                        uri = picked
                        fileName = queryDisplayName(picked)
                        screen = "sign"
                        page = 0
                        pageCount = countPages(picked)
                        signature = null
                        status = "Document loaded. Draw your signature, then tap its position on the page."
                    }
                }

                Surface(Modifier.fillMaxSize(), color = ComposeColor(0xFFF5F7FA)) {
                    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("SignEasy Africa", style = MaterialTheme.typography.headlineMedium)
                        if (screen == "download" || uri == null) {
                            Text("Download or choose a document", style = MaterialTheme.typography.titleLarge)
                            Text("Download a PDF from a direct web link, or choose one already on your phone.")
                            OutlinedTextField(
                                value = pdfUrl, onValueChange = { pdfUrl = it },
                                modifier = Modifier.fillMaxWidth(), singleLine = true,
                                label = { Text("PDF web link") },
                                placeholder = { Text("https://example.com/document.pdf") }
                            )
                            Button(
                                modifier = Modifier.fillMaxWidth(),
                                enabled = pdfUrl.startsWith("https://") && !downloading,
                                onClick = {
                                    scope.launch {
                                        downloading = true
                                        status = "Downloading PDF…"
                                        try {
                                            val file = withContext(Dispatchers.IO) { downloadPdf(pdfUrl) }
                                            val downloadedUri = FileProvider.getUriForFile(this@MainActivity, "${packageName}.fileprovider", file)
                                            uri = downloadedUri
                                            fileName = file.name
                                            page = 0
                                            pageCount = countPages(downloadedUri)
                                            signature = null
                                            screen = "sign"
                                            status = "PDF downloaded. Draw your signature, then place it on the page."
                                        } catch (e: Exception) {
                                            status = "Download failed: ${e.localizedMessage ?: "check the link and try again"}"
                                        } finally { downloading = false }
                                    }
                                }
                            ) { Text(if (downloading) "Downloading…" else "Download PDF") }
                            OutlinedButton(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { picker.launch(arrayOf("application/pdf")) }
                            ) { Text("Choose PDF from phone") }
                            Text("The phone file selector lets you browse Downloads, Documents and other folders.")
                            Divider()
                            Text("Document verification", style = MaterialTheme.typography.titleLarge)
                            Text("Calculate a SHA-256 fingerprint for a PDF. A matching fingerprint confirms the file is byte-for-byte identical to the copy represented by that trusted fingerprint; it does not prove who signed it or whether the signature is legally valid.")
                            OutlinedButton(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { verifyPicker.launch(arrayOf("application/pdf")) }
                            ) { Text("Choose PDF to verify") }
                            if (verificationHash.isNotBlank()) {
                                Text("SHA-256 fingerprint", style = MaterialTheme.typography.labelLarge)
                                SelectionContainer { Text(verificationHash, style = MaterialTheme.typography.bodySmall) }
                                Text("Long-press the fingerprint to copy it, then share it through a trusted channel.", style = MaterialTheme.typography.bodySmall)
                            }
                            OutlinedTextField(
                                value = expectedHash,
                                onValueChange = { expectedHash = it.trim() },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Trusted SHA-256 fingerprint") },
                                placeholder = { Text("Paste the original 64-character fingerprint") }
                            )
                            Button(
                                modifier = Modifier.fillMaxWidth(),
                                enabled = verificationHash.isNotBlank() && expectedHash.isNotBlank(),
                                onClick = {
                                    verificationStatus = if (DocumentFingerprint.matches(verificationHash, expectedHash)) {
                                        "MATCH: this PDF is identical to the file represented by the supplied fingerprint."
                                    } else {
                                        "NO MATCH: the PDF differs from the supplied fingerprint. Do not rely on this file until checked."
                                    }
                                }
                            ) { Text("Compare fingerprints") }
                            Text(verificationStatus, style = MaterialTheme.typography.bodySmall)
                            Divider()
                            Text("Identity verification", style = MaterialTheme.typography.titleLarge)
                            Text("Identity verification is not active in this build. A trusted identity-check provider and secure backend are required to validate identity documents or biometric/liveness checks. SignEasy does not claim to have verified a person's identity.")
                            Text(status, style = MaterialTheme.typography.bodySmall)
                        } else {
                            Text("Document: $fileName", style = MaterialTheme.typography.bodySmall)
                            Text("1. Draw your signature", style = MaterialTheme.typography.titleMedium)
                            Surface(Modifier.fillMaxWidth().height(130.dp), color = ComposeColor.White) {
                                AndroidView(
                                    modifier = Modifier.fillMaxSize().padding(6.dp),
                                    factory = { ctx -> SignatureView(ctx).also { pad = it } },
                                    update = { pad = it }
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { pad?.clear(); signature = null; pdfView?.setSignature(null, signatureWidth); pdfView?.clearPlacements(); placementCount = 0 }) { Text("Clear") }
                                OutlinedButton(onClick = { screen = "download"; uri = null; fileName = "No document selected"; pageCount = 0; signature = null; pendingSignedFile = null }) { Text("Choose another PDF") }
                                Button(onClick = {
                                    val p = pad
                                    if (p == null || p.isBlank()) status = "Draw your signature first."
                                    else {
                                        signature = p.exportCroppedBitmap()
                                        pdfView?.setSignature(signature, signatureWidth)
                                        status = "Signature ready. Tap or drag it to position it."
                                    }
                                }) { Text("Use signature") }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("2. Place signature · Page ${page + 1} of $pageCount", style = MaterialTheme.typography.titleSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    OutlinedButton(enabled = page > 0, onClick = { page--; pdfView?.setPage(page) }) { Text("Previous") }
                                    OutlinedButton(enabled = page < pageCount - 1, onClick = { page++; pdfView?.setPage(page) }) { Text("Next") }
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                OutlinedButton(
                                    enabled = signature != null,
                                    onClick = {
                                        pdfView?.addPlacement()
                                        placementCount = pdfView?.placementCount() ?: placementCount
                                        status = "Signature position added. Move the preview and add another position, or continue to create the PDF."
                                    }
                                ) { Text("Add signature position") }
                                Text("$placementCount additional position(s) saved", style = MaterialTheme.typography.bodySmall)
                            }
                            Surface(Modifier.fillMaxWidth().weight(1f), color = ComposeColor(0xFFE7ECF2)) {
                                AndroidView(
                                    modifier = Modifier.fillMaxSize(),
                                    factory = { ctx -> PdfSigningView(ctx).also { pdfView = it } },
                                    update = { it.setDocument(uri!!, page); it.setSignature(signature, signatureWidth); pdfView = it }
                                )
                            }
                            Text("Signer details (optional)", style = MaterialTheme.typography.titleSmall)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = signerName, onValueChange = { signerName = it }, modifier = Modifier.weight(1f), singleLine = true, label = { Text("Full name") })
                                OutlinedTextField(value = signingDate, onValueChange = { signingDate = it }, modifier = Modifier.weight(1f), singleLine = true, label = { Text("Date") })
                            }
                            Text("3. Adjust signature size")
                            Slider(value = signatureWidth, onValueChange = {
                                signatureWidth = it
                                pdfView?.setSignature(signature, it)
                            }, valueRange = 0.12f..0.55f)
                            Text("Tap or drag the signature on the page to position it.")
                            Button(
                                modifier = Modifier.fillMaxWidth(),
                                enabled = signature != null,
                                onClick = {
                                    val v = pdfView
                                    val docUri = uri
                                    val sig = signature
                                    if (v == null || docUri == null || sig == null) status = "Choose a PDF and create a signature first."
                                    else try {
                                        val placement = v.placement()
                                        pendingSignedFile = signPdf(docUri, sig, v.placementsForExport(), signatureWidth, signerName, signingDate)
                                        status = "Signed PDF created. Save it to your phone or share it."
                                    } catch (e: Exception) {
                                        status = "Could not sign PDF: ${e.localizedMessage ?: "check that the PDF is not password-protected"}"
                                    }
                                }
                            ) { Text("Apply signature and create PDF") }
                            OutlinedButton(
                                modifier = Modifier.fillMaxWidth(),
                                enabled = pendingSignedFile != null,
                                onClick = { pendingSignedFile?.let { saveLauncher.launch("SignEasy-Africa-signed.pdf") } }
                            ) { Text("Save signed PDF to phone") }
                            OutlinedButton(
                                modifier = Modifier.fillMaxWidth(),
                                enabled = pendingSignedFile != null,
                                onClick = { pendingSignedFile?.let { sharePdf(it); status = "Choose an app to share your signed PDF." } }
                            ) { Text("Share signed PDF") }
                            Text(status, style = MaterialTheme.typography.bodySmall)
                            Text("This creates a visible electronic signature, not a certificate-based digital signature or identity verification. Sign only documents you are authorised to sign.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }

    private fun downloadPdf(link: String): File {
        var current = URL(link)
        require(current.protocol.equals("https", ignoreCase = true)) {
            "For your security, PDF downloads must use HTTPS."
        }
        require(current.userInfo == null) { "Links containing embedded usernames or passwords are not allowed." }
        val maxBytes = PdfInputPolicy.MAX_PDF_BYTES
        val documentDir = File(cacheDir, "documents").apply { mkdirs() }
        val output = File(documentDir, "SignEasy-Download-${System.currentTimeMillis()}.pdf")
        var completed = false
        try {
            var redirects = 0
            while (true) {
                val connection = (current.openConnection() as? HttpsURLConnection)
                    ?: error("Only secure HTTPS connections are supported.")
                connection.instanceFollowRedirects = false
                connection.connectTimeout = 15000
                connection.readTimeout = 30000
                connection.requestMethod = "GET"
                connection.setRequestProperty("User-Agent", "SignEasyAfrica/1.2")
                try {
                    val response = connection.responseCode
                    if (response in 300..399) {
                        require(redirects < 5) { "Too many redirects." }
                        val location = connection.getHeaderField("Location")
                            ?: error("The server returned an invalid redirect.")
                        val next = URL(current, location)
                        require(next.protocol.equals("https", ignoreCase = true) && next.userInfo == null) {
                            "The download redirected to an unsafe URL. Only HTTPS redirects are allowed."
                        }
                        current = next
                        redirects++
                        continue
                    }
                    require(response in 200..299) { "The server could not provide the PDF (HTTP $response)." }
                    val contentType = connection.contentType?.substringBefore(";")?.trim()?.lowercase().orEmpty()
                    require(contentType == "application/pdf" || current.path.lowercase().endsWith(".pdf")) {
                        "The link must point directly to a PDF file."
                    }
                    require(connection.contentLengthLong <= maxBytes || connection.contentLengthLong < 0) {
                        "PDF exceeds the 30 MB download limit."
                    }
                    connection.inputStream.use { input ->
                        output.outputStream().buffered().use { out ->
                            val header = ByteArray(5)
                            var headerRead = 0
                            while (headerRead < header.size) {
                                val n = input.read(header, headerRead, header.size - headerRead)
                                if (n < 0) break
                                headerRead += n
                            }
                            require(PdfInputPolicy.hasPdfHeader(header, headerRead)) {
                                "The downloaded file does not contain a valid PDF header."
                            }
                            out.write(header)
                            var total = header.size.toLong()
                            val buffer = ByteArray(8192)
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                total += count
                                require(total <= maxBytes) { "PDF exceeds the 30 MB download limit." }
                                out.write(buffer, 0, count)
                            }
                        }
                    }
                    require(output.length() > 5) { "Downloaded PDF is empty or incomplete." }
                    completed = true
                    return output
                } finally {
                    connection.disconnect()
                }
            }
        } finally {
            if (!completed) output.delete()
        }
    }

    private fun validatePdfUri(uri: Uri) {
        require(uri.scheme == "content") { "Choose a document using the Android file picker." }
        val size = contentResolver.query(
            uri,
            arrayOf(android.provider.OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            val index = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
            if (cursor.moveToFirst() && index >= 0 && !cursor.isNull(index)) cursor.getLong(index) else -1L
        } ?: -1L
        val maxBytes = 30L * 1024L * 1024L
        require(PdfInputPolicy.isWithinSizeLimit(size)) { "PDF exceeds the 30 MB file limit." }
        val header = contentResolver.openInputStream(uri)?.use { input ->
            val bytes = ByteArray(5)
            var read = 0
            while (read < bytes.size) {
                val count = input.read(bytes, read, bytes.size - read)
                if (count < 0) break
                read += count
            }
            if (read == bytes.size) bytes.toString(Charsets.US_ASCII) else ""
        } ?: error("Cannot read the selected document.")
        require(PdfInputPolicy.hasPdfHeader(header.toByteArray(Charsets.US_ASCII))) { "The selected file does not contain a valid PDF header." }
    }

    private fun queryDisplayName(uri: Uri): String =
        contentResolver.query(uri, null, null, null, null)?.use { c ->
            val i = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (c.moveToFirst() && i >= 0) c.getString(i) else "Selected PDF"
        } ?: "Selected PDF"

    private fun countPages(uri: Uri): Int {
        val descriptor = contentResolver.openFileDescriptor(uri, "r") ?: return 0
        return descriptor.use { PdfRenderer(it).use { renderer -> renderer.pageCount } }
    }

    private fun signPdf(uri: Uri, signature: Bitmap, placements: Map<Int, List<Pair<Float, Float>>>, widthFraction: Float, signerName: String, signingDate: String): File {
        val input = contentResolver.openInputStream(uri) ?: error("Cannot open PDF")
        val document = input.use { PDDocument.load(it) }
        try {
            require(placements.isNotEmpty()) { "Add at least one signature position." }
            val bytes = ByteArrayOutputStream().use { out ->
                signature.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.toByteArray()
            }
            val image = PDImageXObject.createFromByteArray(document, bytes, "signature")
            val aspect = signature.height.toFloat() / signature.width.coerceAtLeast(1)
            for ((pageIndex, points) in placements) {
                require(pageIndex in 0 until document.numberOfPages) { "Invalid PDF page" }
                val page = document.getPage(pageIndex)
                val box = page.mediaBox
                val width = minOf(box.width * widthFraction, box.height * 0.7f / aspect)
                val height = width * aspect
                PDPageContentStream(document, page, PDPageContentStream.AppendMode.APPEND, true, true).use { stream ->
                    for ((centerX, centerY) in points) {
                        val x = box.lowerLeftX + centerX * box.width - width / 2f
                        val y = box.lowerLeftY + (1f - centerY) * box.height - height / 2f
                        val safeX = x.coerceIn(box.lowerLeftX, box.upperRightX - width)
                        val safeY = y.coerceIn(box.lowerLeftY, box.upperRightY - height)
                        stream.drawImage(image, safeX, safeY, width, height)
                        val details = listOf(signerName.trim(), signingDate.trim()).filter { it.isNotBlank() }.joinToString("  ·  ")
                        if (details.isNotBlank()) {
                            val safeDetails = details.replace(Regex("[^\\u0020-\\u007E]"), "?").take(120)
                            stream.beginText()
                            stream.setFont(PDType1Font.HELVETICA, 9f)
                            stream.newLineAtOffset(safeX, (safeY - 12f).coerceAtLeast(box.lowerLeftY + 2f))
                            stream.showText(safeDetails)
                            stream.endText()
                        }
                    }
                }
            }
            val documentDir = File(cacheDir, "documents").apply { mkdirs() }
            val output = File(documentDir, "SignEasy-Africa-signed-${System.currentTimeMillis()}.pdf")
            document.save(output)
            return output
        } finally { document.close() }
    }

    private fun sharePdf(file: File) {
        val contentUri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(send, "Share signed PDF"))
    }
}

class SignatureView(context: Context) : View(context) {
    private val path = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 5f
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    override fun onDraw(canvas: Canvas) { super.onDraw(canvas); canvas.drawPath(path, paint) }
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> { path.moveTo(event.x, event.y); invalidate(); return true }
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> {
                path.lineTo(event.x, event.y); invalidate()
                if (event.action == MotionEvent.ACTION_UP) performClick()
                return true
            }
        }
        return true
    }
    override fun performClick(): Boolean { super.performClick(); return true }
    fun clear() { path.reset(); invalidate() }
    fun isBlank() = path.isEmpty
    fun exportCroppedBitmap(): Bitmap {
        val bounds = android.graphics.RectF()
        path.computeBounds(bounds, true)
        require(!path.isEmpty && bounds.width() > 1f && bounds.height() > 1f) { "Draw a signature first" }
        val pad = 8f
        val left = (bounds.left - pad).toInt().coerceAtLeast(0)
        val top = (bounds.top - pad).toInt().coerceAtLeast(0)
        val right = (bounds.right + pad).toInt().coerceAtMost(width)
        val bottom = (bounds.bottom + pad).toInt().coerceAtMost(height)
        return Bitmap.createBitmap(right - left, bottom - top, Bitmap.Config.ARGB_8888).also {
            Canvas(it).drawPath(Path(path).apply { offset(-left.toFloat(), -top.toFloat()) }, paint)
        }
    }
}

class PdfSigningView(context: Context) : View(context) {
    private var descriptor: ParcelFileDescriptor? = null
    private var renderer: PdfRenderer? = null
    private var currentUri: Uri? = null
    private var pageIndex = -1
    private var pageBitmap: Bitmap? = null
    private var signature: Bitmap? = null
    private var signatureWidth = 0.28f
    private var centerX = 0.5f
    private var centerY = 0.78f
    private val pageRect = RectF()
    private val pagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val signaturePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val savedPlacements = mutableMapOf<Int, MutableList<Pair<Float, Float>>>()

    fun addPlacement() {
        if (pageIndex >= 0) {
            savedPlacements.getOrPut(pageIndex) { mutableListOf() }
                .add(Pair(centerX.coerceIn(0.02f, 0.98f), centerY.coerceIn(0.02f, 0.98f)))
            invalidate()
        }
    }

    fun clearPlacements() {
        savedPlacements.clear()
        invalidate()
    }

    fun placementCount(): Int = savedPlacements.values.sumOf { it.size }

    fun placementsForExport(): Map<Int, List<Pair<Float, Float>>> {
        val result = savedPlacements.mapValues { it.value.toMutableList() }.toMutableMap()
        if (pageIndex >= 0) {
            val current = Pair(centerX.coerceIn(0.02f, 0.98f), centerY.coerceIn(0.02f, 0.98f))
            val pagePlacements = result.getOrPut(pageIndex) { mutableListOf() }
            if (pagePlacements.lastOrNull() != current) pagePlacements.add(current)
        }
        return result.mapValues { it.value.toList() }
    }

    fun setDocument(uri: Uri, page: Int) {
        if (currentUri != uri) {
            closeDocument()
            descriptor = context.contentResolver.openFileDescriptor(uri, "r")
                ?: throw IllegalStateException("Cannot open PDF")
            renderer = PdfRenderer(descriptor!!)
            currentUri = uri
            pageIndex = -1
        }
        if (pageIndex != page) {
            pageBitmap?.recycle()
            val pdfPage = renderer!!.openPage(page)
            val scale = 2
            pageBitmap = Bitmap.createBitmap(pdfPage.width * scale, pdfPage.height * scale, Bitmap.Config.ARGB_8888)
            Canvas(pageBitmap!!).drawColor(Color.WHITE)
            pdfPage.render(pageBitmap!!, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            pdfPage.close()
            pageIndex = page
            centerX = 0.5f
            centerY = 0.78f
        }
        invalidate()
    }

    fun setPage(page: Int) { currentUri?.let { setDocument(it, page) } }
    fun setSignature(bitmap: Bitmap?, width: Float) { signature = bitmap; signatureWidth = width; invalidate() }
    fun placement() = Pair(centerX.coerceIn(0.02f, 0.98f), centerY.coerceIn(0.02f, 0.98f))

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.rgb(231, 236, 242))
        val bitmap = pageBitmap ?: return
        val scale = minOf(width.toFloat() / bitmap.width, height.toFloat() / bitmap.height)
        val w = bitmap.width * scale
        val h = bitmap.height * scale
        pageRect.set((width - w) / 2f, (height - h) / 2f, (width + w) / 2f, (height + h) / 2f)
        canvas.drawBitmap(bitmap, null, pageRect, pagePaint)
        signature?.let { sig ->
            val sw = pageRect.width() * signatureWidth
            val sh = sw * sig.height.toFloat() / sig.width.coerceAtLeast(1)
            savedPlacements[pageIndex]?.forEach { (savedX, savedY) ->
                val left = pageRect.left + savedX * pageRect.width() - sw / 2f
                val top = pageRect.top + savedY * pageRect.height() - sh / 2f
                canvas.drawBitmap(sig, null, RectF(left, top, left + sw, top + sh), signaturePaint)
            }
            val left = pageRect.left + centerX * pageRect.width() - sw / 2f
            val top = pageRect.top + centerY * pageRect.height() - sh / 2f
            canvas.drawBitmap(sig, null, RectF(left, top, left + sw, top + sh), signaturePaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                if (pageRect.contains(event.x, event.y)) {
                    centerX = ((event.x - pageRect.left) / pageRect.width()).coerceIn(0.02f, 0.98f)
                    centerY = ((event.y - pageRect.top) / pageRect.height()).coerceIn(0.02f, 0.98f)
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_UP -> { performClick(); return true }
        }
        return true
    }
    override fun performClick(): Boolean { super.performClick(); return true }

    private fun closeDocument() {
        pageBitmap?.recycle(); pageBitmap = null
        renderer?.close(); renderer = null
        descriptor?.close(); descriptor = null
    }
    override fun onDetachedFromWindow() { closeDocument(); super.onDetachedFromWindow() }
}
