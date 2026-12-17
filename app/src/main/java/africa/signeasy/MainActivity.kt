package africa.signeasy

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.net.Uri
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PDFBoxResourceLoader.init(applicationContext)
        setContent {
            MaterialTheme {
                var signatureView by remember { mutableStateOf<SignatureView?>(null) }
                var selectedPdf by remember { mutableStateOf<Uri?>(null) }
                var selectedPdfName by remember { mutableStateOf("No PDF selected") }
                var status by remember { mutableStateOf("Draw your signature, then choose a PDF.") }
                val pdfPicker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        selectedPdf = uri
                        selectedPdfName = queryDisplayName(uri)
                        status = "PDF ready: $selectedPdfName"
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = ComposeColor(0xFFF6F7FB)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("SignEasy Africa", style = MaterialTheme.typography.headlineMedium)
                        Text("Sign an existing PDF on your device.", style = MaterialTheme.typography.bodyMedium)
                        Text("1. Draw your signature", style = MaterialTheme.typography.titleMedium)
                        Surface(
                            modifier = Modifier.fillMaxWidth().height(220.dp),
                            shape = RoundedCornerShape(16.dp),
                            color = ComposeColor.White,
                            shadowElevation = 2.dp
                        ) {
                            AndroidView(
                                modifier = Modifier.fillMaxSize().padding(8.dp),
                                factory = { context -> SignatureView(context).also { signatureView = it } },
                                update = { signatureView = it }
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = {
                                signatureView?.clear()
                                status = "Signature cleared."
                            }) { Text("Clear") }
                            OutlinedButton(onClick = { pdfPicker.launch(arrayOf("application/pdf")) }) {
                                Text("Choose PDF")
                            }
                        }
                        Text("2. Selected document: $selectedPdfName", style = MaterialTheme.typography.bodySmall)
                        Button(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                val view = signatureView
                                val uri = selectedPdf
                                if (view == null || view.isBlank()) {
                                    status = "Please draw your signature first."
                                } else if (uri == null) {
                                    status = "Choose a PDF document first."
                                } else {
                                    try {
                                        val signed = signExistingPdf(this@MainActivity, uri, view.exportBitmap())
                                        sharePdf(signed)
                                        status = "Signed copy created. Your original PDF is unchanged."
                                    } catch (error: Exception) {
                                        status = "Could not sign PDF: ${error.localizedMessage ?: "check that the PDF is not password-protected"}"
                                    }
                                }
                            }
                        ) { Text("Sign and share PDF") }
                        Text(status, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.weight(1f))
                        Text(
                            "The signature image is placed near the bottom of the last page. This is a visible electronic signature, not a certificate-based digital signature or identity verification. Review the signed copy before sharing.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }

    private fun queryDisplayName(uri: Uri): String {
        return contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && index >= 0) cursor.getString(index) else "Selected PDF"
        } ?: "Selected PDF"
    }

    private fun signExistingPdf(context: Context, source: Uri, signature: Bitmap): File {
        val input = context.contentResolver.openInputStream(source)
            ?: throw IllegalStateException("Could not open the selected PDF")
        val document = input.use { PDDocument.load(it) }
        try {
            if (document.numberOfPages == 0) throw IllegalArgumentException("The PDF has no pages")
            val page = document.getPage(document.numberOfPages - 1)
            val pageBox = page.mediaBox
            val imageBytes = ByteArrayOutputStream().use { output ->
                signature.compress(Bitmap.CompressFormat.PNG, 100, output)
                output.toByteArray()
            }
            val image = PDImageXObject.createFromByteArray(document, imageBytes, "signature")
            val width = minOf(220f, pageBox.width - 40f).coerceAtLeast(80f)
            val height = width * signature.height.toFloat() / signature.width.coerceAtLeast(1)
            val x = (pageBox.lowerLeftX + 24f).coerceAtLeast(0f)
            val y = (pageBox.lowerLeftY + 24f).coerceAtLeast(0f)
            PDPageContentStream(
                document,
                page,
                PDPageContentStream.AppendMode.APPEND,
                true,
                true
            ).use { stream ->
                stream.drawImage(image, x, y, width, height.coerceAtMost(100f))
            }
            val output = File(context.cacheDir, "SignEasy-Africa-signed-${System.currentTimeMillis()}.pdf")
            document.save(output)
            return output
        } finally {
            document.close()
        }
    }

    private fun sharePdf(file: File) {
        val uri: Uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, "Share signed PDF"))
    }
}

class SignatureView(context: Context) : View(context) {
    private val signaturePath = Path()
    private val signaturePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = 5f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawPath(signaturePath, signaturePaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                signaturePath.moveTo(event.x, event.y)
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                signaturePath.lineTo(event.x, event.y)
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP -> {
                signaturePath.lineTo(event.x, event.y)
                invalidate()
                performClick()
                return true
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    fun clear() {
        signaturePath.reset()
        invalidate()
    }

    fun isBlank(): Boolean = signaturePath.isEmpty

    fun exportBitmap(): Bitmap {
        val safeWidth = width.coerceAtLeast(1)
        val safeHeight = height.coerceAtLeast(1)
        return Bitmap.createBitmap(safeWidth, safeHeight, Bitmap.Config.ARGB_8888).also { bitmap ->
            Canvas(bitmap).drawPath(signaturePath, signaturePaint)
        }
    }
}
