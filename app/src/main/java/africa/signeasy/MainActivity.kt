package africa.signeasy

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.view.MotionEvent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                var signatureView by remember { mutableStateOf<SignatureView?>(null) }
                var status by remember { mutableStateOf("Draw your signature in the box below.") }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = ComposeColor(0xFFF6F7FB)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("SignEasy Africa", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            "Your signature, captured on your device.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text("1. Sign below", style = MaterialTheme.typography.titleMedium)
                        Surface(
                            modifier = Modifier.fillMaxWidth().height(270.dp),
                            shape = RoundedCornerShape(16.dp),
                            color = ComposeColor.White,
                            shadowElevation = 2.dp
                        ) {
                            AndroidView(
                                modifier = Modifier.fillMaxSize().padding(8.dp),
                                factory = { context ->
                                    SignatureView(context).also { signatureView = it }
                                },
                                update = { signatureView = it }
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(
                                onClick = {
                                    signatureView?.clear()
                                    status = "Signature cleared."
                                }
                            ) { Text("Clear") }
                            Button(
                                onClick = {
                                    val view = signatureView
                                    if (view == null || view.isBlank()) {
                                        status = "Please draw your signature first."
                                    } else {
                                        try {
                                            val file = createSignedPdf(this@MainActivity, view.exportBitmap())
                                            sharePdf(file)
                                            status = "PDF created. Choose an app to share it."
                                        } catch (error: Exception) {
                                            status = "Could not create PDF: ${error.localizedMessage ?: "unknown error"}"
                                        }
                                    }
                                }
                            ) { Text("Create signed PDF") }
                        }
                        Text(status, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.weight(1f))
                        Text(
                            "This first version creates a PDF containing your drawn signature. Review the document before sharing. Only sign documents you are authorised to sign.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }

    private fun createSignedPdf(context: Context, signature: Bitmap): File {
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        val heading = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 48, 86)
            textSize = 26f
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
        }
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 15f
        }
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.LTGRAY
            strokeWidth = 1.5f
        }

        canvas.drawText("SignEasy Africa", 48f, 70f, heading)
        canvas.drawText("Signature record", 48f, 108f, body)
        canvas.drawLine(48f, 130f, 547f, 130f, line)
        canvas.drawText("Electronic signature", 48f, 180f, body)
        val target = RectF(48f, 205f, 547f, 390f)
        canvas.drawRect(target, line)
        val inset = RectF(58f, 215f, 537f, 380f)
        canvas.drawBitmap(signature, null, inset, Paint(Paint.FILTER_BITMAP_FLAG))
        canvas.drawText(
            "Created: " + SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date()),
            48f, 430f, body
        )
        canvas.drawText("Signed using SignEasy Africa on this device.", 48f, 458f, body)
        document.finishPage(page)

        val output = File(context.cacheDir, "SignEasy-Africa-${System.currentTimeMillis()}.pdf")
        FileOutputStream(output).use { document.writeTo(it) }
        document.close()
        return output
    }

    private fun sharePdf(file: File) {
        val uri: Uri = FileProvider.getUriForFile(
            this,
            "${packageName}.fileprovider",
            file
        )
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
    private val backgroundPaint = Paint().apply { color = Color.WHITE }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), backgroundPaint)
        canvas.drawPath(signaturePath, signaturePaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                signaturePath.moveTo(x, y)
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                signaturePath.lineTo(x, y)
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP -> {
                signaturePath.lineTo(x, y)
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
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)
            canvas.drawPath(signaturePath, signaturePaint)
        }
    }
}
