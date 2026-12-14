package com.example.system

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class ImportedDocumentResult(
    val displayName: String,
    val mimeType: String,
    val pageCount: Int,
    val extractedText: String,
    val previewImageUri: String?,
    val sourceUri: String
)

data class CreatedPdfResult(
    val fileName: String,
    val filePath: String,
    val contentUri: Uri
)

object PdfDocumentEngine {

    suspend fun readDocument(context: Context, uri: Uri): ImportedDocumentResult = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val mimeType = resolver.getType(uri) ?: "application/octet-stream"
        var displayName = "document"
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    displayName = cursor.getString(idx) ?: displayName
                }
            }
        }

        val isPdf = mimeType.contains("pdf", ignoreCase = true) ||
            displayName.endsWith(".pdf", ignoreCase = true)

        if (isPdf) {
            readPdfFile(context, uri, displayName, mimeType)
        } else {
            val text = resolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                it.readText()
            }.orEmpty()
            ImportedDocumentResult(
                displayName = displayName,
                mimeType = mimeType,
                pageCount = 1,
                extractedText = text.take(12_000),
                previewImageUri = null,
                sourceUri = uri.toString()
            )
        }
    }

    private fun readPdfFile(
        context: Context,
        uri: Uri,
        displayName: String,
        mimeType: String
    ): ImportedDocumentResult {
        var pageCount = 0
        var previewUri: String? = null

        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                pageCount = renderer.pageCount
                if (pageCount > 0) {
                    renderer.openPage(0).use { page ->
                        val scale = 2
                        val width = (page.width * scale).coerceIn(600, 1600)
                        val height = (page.height * scale).coerceIn(800, 2200)
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bitmap)
                        canvas.drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
                        val outFile = File(dir, "pdf_page_${System.currentTimeMillis()}.png")
                        FileOutputStream(outFile).use { fos ->
                            bitmap.compress(Bitmap.CompressFormat.PNG, 92, fos)
                        }
                        previewUri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            outFile
                        ).toString()
                    }
                }
            }
        }

        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
        val asciiSnippet = extractPrintableStringsFromPdfBytes(rawBytes)

        return ImportedDocumentResult(
            displayName = displayName,
            mimeType = mimeType,
            pageCount = pageCount,
            extractedText = asciiSnippet,
            previewImageUri = previewUri,
            sourceUri = uri.toString()
        )
    }

    private fun extractPrintableStringsFromPdfBytes(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val raw = String(bytes, Charsets.ISO_8859_1)
        val regex = Regex("\\(([^()]{3,120})\\)")
        val matches = regex.findAll(raw)
            .map { it.groupValues[1].replace(Regex("[^\\p{L}\\p{N}\\s.,:;!?\\-_/+()=]"), " ").trim() }
            .filter { it.length >= 4 }
            .take(40)
            .toList()
        return if (matches.isNotEmpty()) {
            matches.joinToString("\n")
        } else {
            ""
        }
    }

    suspend fun createPdf(
        context: Context,
        title: String,
        bodyContent: String
    ): CreatedPdfResult = withContext(Dispatchers.IO) {
        val pdfDocument = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 42

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B132B")
            textSize = 18f
            isFakeBoldText = true
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 13f
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 10f
        }

        val fullText = bodyContent.ifBlank { "مستند فارغ من MITB" }
        val usableWidth = pageWidth - margin * 2

        val titleLayout = StaticLayout.Builder
            .obtain(title.ifBlank { "مستند MITB" }, 0, title.ifBlank { "مستند MITB" }.length, titlePaint, usableWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(4f, 1.15f)
            .build()

        val bodyLayout = StaticLayout.Builder
            .obtain(fullText, 0, fullText.length, bodyPaint, usableWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(5f, 1.25f)
            .build()

        val linesPerPageStartY = margin + titleLayout.height + 24
        val bottomLimit = pageHeight - margin - 24
        var currentLine = 0
        var pageNumber = 1

        while (currentLine < bodyLayout.lineCount || pageNumber == 1) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            val page = pdfDocument.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            var yCursor = margin.toFloat()
            if (pageNumber == 1) {
                canvas.save()
                canvas.translate(margin.toFloat(), yCursor)
                titleLayout.draw(canvas)
                canvas.restore()
                yCursor = linesPerPageStartY.toFloat()
            }

            while (currentLine < bodyLayout.lineCount) {
                val lineTop = bodyLayout.getLineTop(currentLine)
                val lineBottom = bodyLayout.getLineBottom(currentLine)
                val lineHeight = (lineBottom - lineTop).toFloat()
                if (yCursor + lineHeight > bottomLimit) {
                    break
                }
                val start = bodyLayout.getLineStart(currentLine)
                val end = bodyLayout.getLineEnd(currentLine)
                val lineText = fullText.substring(start, end)
                canvas.drawText(lineText, margin.toFloat(), yCursor - bodyLayout.getLineAscent(currentLine), bodyPaint)
                yCursor += lineHeight
                currentLine++
            }

            canvas.drawText("MITB AI • صفحة $pageNumber", margin.toFloat(), (pageHeight - 20).toFloat(), footerPaint)
            pdfDocument.finishPage(page)
            pageNumber++
            if (currentLine >= bodyLayout.lineCount) break
        }

        val safeName = title.replace(Regex("[^\\p{L}\\p{N}_-]+"), "_").take(28).ifBlank { "mitb_doc" }
        val fileName = "${safeName}_${System.currentTimeMillis()}.pdf"
        val dir = File(context.filesDir, "pdfs").apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { out ->
            pdfDocument.writeTo(out)
        }
        pdfDocument.close()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        CreatedPdfResult(
            fileName = fileName,
            filePath = file.absolutePath,
            contentUri = uri
        )
    }

    suspend fun copyPdfToUri(context: Context, sourcePath: String, targetUri: Uri): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val source = File(sourcePath)
                if (!source.exists()) return@withContext false
                context.contentResolver.openOutputStream(targetUri)?.use { out ->
                    source.inputStream().use { input ->
                        input.copyTo(out)
                    }
                }
                true
            } catch (_: Exception) {
                false
            }
        }
}
