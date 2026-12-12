package com.tapocdev.packpulse.data.medical

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.zip.Inflater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object VetClinicTextExtractor {

    private const val MIN_EMBEDDED_IMAGE_BYTES = 10_000
    private const val MAX_EXTRACTED_IMAGES = 6

    suspend fun extractReadableText(
        file: File,
        mimeType: String
    ): String = withContext(Dispatchers.IO) {
        if (!file.exists() || !file.isFile || file.length() <= 0L) return@withContext ""
        val lowerName = file.name.lowercase()
        val lowerMime = mimeType.lowercase()

        when {
            lowerMime == "application/pdf" || lowerName.endsWith(".pdf") -> {
                val bytes = runCatching { file.readBytes() }.getOrNull() ?: return@withContext ""
                extractTextFromPdfBytes(bytes)
            }

            lowerMime.startsWith("image/") -> ""

            lowerMime.contains("html") || lowerName.endsWith(".html") || lowerName.endsWith(".htm") -> {
                val raw = runCatching { file.readText(StandardCharsets.UTF_8) }.getOrDefault("")
                stripHtml(raw)
            }

            lowerMime.contains("rtf") || lowerName.endsWith(".rtf") -> {
                val raw = runCatching { file.readText(StandardCharsets.UTF_8) }.getOrDefault("")
                stripRtf(raw)
            }

            else -> {
                runCatching {
                    val bytes = file.readBytes()
                    if (isMostlyPrintableText(bytes)) {
                        String(bytes, StandardCharsets.UTF_8).trim()
                    } else {
                        extractReadableAsciiRuns(bytes)
                    }
                }.getOrDefault("")
            }
        }
    }

    fun extractTextFromPdfBytes(pdfBytes: ByteArray): String {
        if (pdfBytes.isEmpty()) return ""
        val content = String(pdfBytes, StandardCharsets.ISO_8859_1)
        val extractedBlocks = mutableListOf<String>()

        var cursor = 0
        while (cursor < content.length) {
            val streamIdx = content.indexOf("stream", cursor)
            if (streamIdx < 0) break

            // Ensure "stream" is preceded by dictionary or whitespace and followed by CR/LF
            val afterKeyword = streamIdx + 6
            val dataStart = when {
                afterKeyword + 1 < content.length &&
                    content[afterKeyword] == '\r' && content[afterKeyword + 1] == '\n' -> afterKeyword + 2
                afterKeyword < content.length && content[afterKeyword] == '\n' -> afterKeyword + 1
                afterKeyword < content.length && content[afterKeyword] == '\r' -> afterKeyword + 1
                else -> {
                    cursor = afterKeyword
                    continue
                }
            }

            val endStreamIdx = content.indexOf("endstream", dataStart)
            if (endStreamIdx < 0) break

            val headerStart = (streamIdx - 400).coerceAtLeast(0)
            val streamHeader = content.substring(headerStart, streamIdx)

            // Skip pure image XObjects
            val isImageXObject = streamHeader.contains("/Subtype") &&
                streamHeader.contains("/Image")

            if (!isImageXObject && endStreamIdx > dataStart) {
                var dataEnd = endStreamIdx
                while (dataEnd > dataStart && (pdfBytes[dataEnd - 1] == '\n'.code.toByte() || pdfBytes[dataEnd - 1] == '\r'.code.toByte())) {
                    dataEnd--
                }
                val rawSlice = pdfBytes.copyOfRange(dataStart, dataEnd)
                val decodedBytes = if (streamHeader.contains("/FlateDecode")) {
                    inflateBytes(rawSlice) ?: rawSlice
                } else {
                    rawSlice
                }
                val streamText = String(decodedBytes, StandardCharsets.ISO_8859_1)
                if (streamText.contains("BT") && (streamText.contains("Tj") || streamText.contains("TJ"))) {
                    val parsed = parsePdfContentStreamText(streamText)
                    if (parsed.isNotBlank()) {
                        extractedBlocks += parsed
                    }
                }
            }

            cursor = endStreamIdx + 9
        }

        // Fallback: uncompressed text directly outside recognized stream headers
        if (extractedBlocks.isEmpty() && content.contains("BT") && (content.contains("Tj") || content.contains("TJ"))) {
            val fallback = parsePdfContentStreamText(content)
            if (fallback.isNotBlank()) {
                extractedBlocks += fallback
            }
        }

        return extractedBlocks
            .joinToString("\n")
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    fun extractPdfEmbeddedJpegs(pdfBytes: ByteArray): List<ByteArray> {
        if (pdfBytes.isEmpty()) return emptyList()
        val content = String(pdfBytes, StandardCharsets.ISO_8859_1)
        val images = mutableListOf<ByteArray>()

        var cursor = 0
        while (cursor < content.length && images.size < MAX_EXTRACTED_IMAGES) {
            val streamIdx = content.indexOf("stream", cursor)
            if (streamIdx < 0) break

            val afterKeyword = streamIdx + 6
            val dataStart = when {
                afterKeyword + 1 < content.length &&
                    content[afterKeyword] == '\r' && content[afterKeyword + 1] == '\n' -> afterKeyword + 2
                afterKeyword < content.length && content[afterKeyword] == '\n' -> afterKeyword + 1
                else -> {
                    cursor = afterKeyword
                    continue
                }
            }
            val endStreamIdx = content.indexOf("endstream", dataStart)
            if (endStreamIdx < 0) break

            val headerStart = (streamIdx - 400).coerceAtLeast(0)
            val streamHeader = content.substring(headerStart, streamIdx)

            if (streamHeader.contains("/DCTDecode") && endStreamIdx - dataStart >= MIN_EMBEDDED_IMAGE_BYTES) {
                var dataEnd = endStreamIdx
                while (dataEnd > dataStart && (pdfBytes[dataEnd - 1] == '\n'.code.toByte() || pdfBytes[dataEnd - 1] == '\r'.code.toByte())) {
                    dataEnd--
                }
                if (dataEnd - dataStart >= MIN_EMBEDDED_IMAGE_BYTES &&
                    pdfBytes[dataStart] == 0xFF.toByte() &&
                    pdfBytes[dataStart + 1] == 0xD8.toByte()
                ) {
                    images += pdfBytes.copyOfRange(dataStart, dataEnd)
                }
            }

            cursor = endStreamIdx + 9
        }

        return images
    }

    suspend fun getPdfPageCount(file: File): Int = withContext(Dispatchers.IO) {
        if (!file.exists() || !file.isFile) return@withContext 0
        runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    renderer.pageCount
                }
            }
        }.getOrDefault(0)
    }

    suspend fun renderPdfPageBitmap(
        file: File,
        pageIndex: Int,
        maxWidthPx: Int = 1400
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (!file.exists() || !file.isFile) return@withContext null
        runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (pageIndex < 0 || pageIndex >= renderer.pageCount) return@withContext null
                    renderer.openPage(pageIndex).use { page ->
                        val scale = (maxWidthPx.toFloat() / page.width.coerceAtLeast(1)).coerceIn(1f, 3f)
                        val width = (page.width * scale).toInt().coerceAtLeast(1)
                        val height = (page.height * scale).toInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        Canvas(bitmap).drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        }.getOrNull()
    }

    internal fun parsePdfContentStreamText(stream: String): String {
        val out = StringBuilder()
        var i = 0
        val n = stream.length
        var inTextBlock = false
        val currentTokens = mutableListOf<String>()

        while (i < n) {
            val ch = stream[i]
            when {
                ch == '(' && inTextBlock -> {
                    val (decoded, nextIndex) = readPdfLiteralString(stream, i)
                    currentTokens += decoded
                    i = nextIndex
                }

                ch == '<' && inTextBlock && i + 1 < n && stream[i + 1] != '<' -> {
                    val (decoded, nextIndex) = readPdfHexString(stream, i)
                    currentTokens += decoded
                    i = nextIndex
                }

                ch == '[' && inTextBlock -> {
                    val (decoded, nextIndex) = readPdfTextArray(stream, i)
                    currentTokens += decoded
                    i = nextIndex
                }

                ch.isLetter() || ch == '\'' || ch == '"' || ch == '*' -> {
                    val start = i
                    i++
                    while (i < n && (stream[i].isLetterOrDigit() || stream[i] == '*')) {
                        i++
                    }
                    val op = stream.substring(start, i)
                    when (op) {
                        "BT" -> {
                            inTextBlock = true
                            currentTokens.clear()
                        }

                        "ET" -> {
                            if (out.isNotEmpty() && !out.endsWith("\n")) {
                                out.append('\n')
                            }
                            inTextBlock = false
                            currentTokens.clear()
                        }

                        "Tj", "TJ" -> {
                            if (inTextBlock && currentTokens.isNotEmpty()) {
                                val segment = currentTokens.joinToString("")
                                if (segment.isNotEmpty()) {
                                    if (out.isNotEmpty() && !out.endsWith("\n") && !out.endsWith(" ") && !segment.startsWith(" ")) {
                                        out.append(' ')
                                    }
                                    out.append(segment)
                                }
                                currentTokens.clear()
                            }
                        }

                        "'", "\"" -> {
                            if (inTextBlock && currentTokens.isNotEmpty()) {
                                if (out.isNotEmpty() && !out.endsWith("\n")) out.append('\n')
                                out.append(currentTokens.joinToString(""))
                                currentTokens.clear()
                            }
                        }

                        "T*", "Td", "TD", "Tm" -> {
                            if (inTextBlock && out.isNotEmpty() && !out.endsWith("\n")) {
                                out.append('\n')
                            }
                            currentTokens.clear()
                        }
                    }
                }

                else -> i++
            }
        }

        return out.toString()
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }

    private fun readPdfLiteralString(stream: String, startIndex: Int): Pair<String, Int> {
        val sb = StringBuilder()
        var i = startIndex + 1
        var depth = 1
        val n = stream.length
        while (i < n && depth > 0) {
            val c = stream[i]
            when {
                c == '\\' && i + 1 < n -> {
                    val next = stream[i + 1]
                    when (next) {
                        'n' -> {
                            sb.append('\n')
                            i += 2
                        }
                        'r' -> {
                            sb.append('\n')
                            i += 2
                        }
                        't' -> {
                            sb.append(' ')
                            i += 2
                        }
                        '(', ')', '\\' -> {
                            sb.append(next)
                            i += 2
                        }
                        in '0'..'7' -> {
                            var oct = ""
                            var k = i + 1
                            while (k < n && k < i + 4 && stream[k] in '0'..'7') {
                                oct += stream[k]
                                k++
                            }
                            val code = oct.toIntOrNull(8)
                            if (code != null && code in 32..126) {
                                sb.append(code.toChar())
                            }
                            i = k
                        }
                        '\r', '\n' -> {
                            i += 2
                        }
                        else -> {
                            sb.append(next)
                            i += 2
                        }
                    }
                }

                c == '(' -> {
                    depth++
                    sb.append(c)
                    i++
                }

                c == ')' -> {
                    depth--
                    if (depth > 0) sb.append(c)
                    i++
                }

                else -> {
                    if (c.code in 32..126 || c == '\n' || c == '\t') {
                        sb.append(c)
                    }
                    i++
                }
            }
        }
        return sb.toString() to i
    }

    private fun readPdfHexString(stream: String, startIndex: Int): Pair<String, Int> {
        val close = stream.indexOf('>', startIndex + 1)
        if (close < 0) return "" to stream.length
        val hex = stream.substring(startIndex + 1, close).filter { !it.isWhitespace() }
        if (hex.length < 2) return "" to (close + 1)
        val padded = if (hex.length % 2 == 1) "${hex}0" else hex
        val sb = StringBuilder()
        var idx = 0
        while (idx + 1 < padded.length) {
            val byteVal = padded.substring(idx, idx + 2).toIntOrNull(16) ?: 0
            if (byteVal in 32..126) {
                sb.append(byteVal.toChar())
            }
            idx += 2
        }
        return sb.toString() to (close + 1)
    }

    private fun readPdfTextArray(stream: String, startIndex: Int): Pair<String, Int> {
        val sb = StringBuilder()
        var i = startIndex + 1
        val n = stream.length
        val numBuf = StringBuilder()
        while (i < n && stream[i] != ']') {
            val c = stream[i]
            when {
                c == '(' -> {
                    appendKerningSpaceIfNeeded(numBuf, sb)
                    val (text, nextIdx) = readPdfLiteralString(stream, i)
                    sb.append(text)
                    i = nextIdx
                }

                c == '<' && i + 1 < n && stream[i + 1] != '<' -> {
                    appendKerningSpaceIfNeeded(numBuf, sb)
                    val (text, nextIdx) = readPdfHexString(stream, i)
                    sb.append(text)
                    i = nextIdx
                }

                c == '-' || c == '.' || c.isDigit() -> {
                    numBuf.append(c)
                    i++
                }

                else -> {
                    appendKerningSpaceIfNeeded(numBuf, sb)
                    i++
                }
            }
        }
        return sb.toString() to (i + 1).coerceAtMost(n)
    }

    private fun appendKerningSpaceIfNeeded(numBuf: StringBuilder, out: StringBuilder) {
        if (numBuf.isNotEmpty()) {
            val adjustment = numBuf.toString().toDoubleOrNull()
            numBuf.clear()
            if (adjustment != null && adjustment <= -120.0 && out.isNotEmpty() && !out.endsWith(" ")) {
                out.append(' ')
            }
        }
    }

    private fun inflateBytes(compressed: ByteArray): ByteArray? {
        return tryInflate(compressed, nowrap = false)
            ?: tryInflate(compressed, nowrap = true)
    }

    private fun tryInflate(compressed: ByteArray, nowrap: Boolean): ByteArray? {
        val inflater = Inflater(nowrap)
        return try {
            inflater.setInput(compressed)
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            var guard = 0
            while (!inflater.finished() && guard < 2048) {
                val count = inflater.inflate(buffer)
                if (count == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) break
                } else {
                    output.write(buffer, 0, count)
                }
                guard++
            }
            val result = output.toByteArray()
            if (result.isNotEmpty()) result else null
        } catch (_: Exception) {
            null
        } finally {
            inflater.end()
        }
    }

    internal fun stripHtml(html: String): String {
        return html
            .replace(Regex("(?is)<(script|style)[^>]*>.*?</\\1>"), " ")
            .replace(Regex("(?i)<br\\s*/?>|</p>|</div>|</tr>|</li>"), "\n")
            .replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .lines()
            .map { it.trim().replace(Regex("\\s+"), " ") }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }

    internal fun stripRtf(rtf: String): String {
        return rtf
            .replace(Regex("\\\\par\\b"), "\n")
            .replace(Regex("\\\\line\\b"), "\n")
            .replace(Regex("\\\\'[0-9a-fA-F]{2}"), "")
            .replace(Regex("\\\\[a-zA-Z]+-?\\d*\\s?"), "")
            .replace("{", "")
            .replace("}", "")
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }

    private fun isMostlyPrintableText(bytes: ByteArray): Boolean {
        if (bytes.isEmpty()) return false
        val sampleSize = bytes.size.coerceAtMost(2048)
        var printable = 0
        for (idx in 0 until sampleSize) {
            val b = bytes[idx].toInt() and 0xFF
            if (b == 9 || b == 10 || b == 13 || b in 32..126 || b >= 160) {
                printable++
            }
        }
        return printable.toDouble() / sampleSize >= 0.85
    }

    private fun extractReadableAsciiRuns(bytes: ByteArray): String {
        val sb = StringBuilder()
        val run = StringBuilder()
        for (b in bytes) {
            val c = b.toInt() and 0xFF
            if (c in 32..126) {
                run.append(c.toChar())
            } else {
                if (run.length >= 6) {
                    sb.append(run).append('\n')
                }
                run.clear()
            }
        }
        if (run.length >= 6) {
            sb.append(run)
        }
        return sb.toString().trim()
    }
}
