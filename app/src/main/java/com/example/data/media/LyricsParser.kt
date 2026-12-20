package com.example.data.media

import com.example.domain.model.LyricLine
import com.example.domain.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.nio.charset.Charset
import java.util.regex.Pattern
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LyricsParser @Inject constructor() {

    private val lrcLinePattern = Pattern.compile("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?](.*)""")

    suspend fun loadLyrics(song: Song): List<LyricLine> = withContext(Dispatchers.IO) {
        // 1. Check .lrc sidecar file in the same folder
        if (song.filePath.isNotBlank()) {
            val audioFile = File(song.filePath)
            val baseName = audioFile.nameWithoutExtension
            val parent = audioFile.parentFile
            if (parent != null) {
                val candidates = listOf(
                    File(parent, "$baseName.lrc"),
                    File(parent, "$baseName.LRC"),
                    File(parent, "${song.title}.lrc")
                )
                val sidecar = candidates.firstOrNull { it.exists() && it.canRead() }
                if (sidecar != null) {
                    val text = runCatching { sidecar.readText(Charsets.UTF_8) }.getOrNull()
                    if (!text.isNullOrBlank()) {
                        val parsed = parseLrcText(text)
                        if (parsed.isNotEmpty()) return@withContext parsed
                    }
                }
            }

            // 2. Fallback: extract embedded ID3v2 USLT (unsynced lyrics) or SYLT frames from MP3 files
            if (audioFile.exists() && audioFile.canRead()) {
                val embedded = runCatching { extractEmbeddedId3Lyrics(audioFile) }.getOrNull()
                if (!embedded.isNullOrBlank()) {
                    val parsedLrc = parseLrcText(embedded)
                    if (parsedLrc.isNotEmpty()) return@withContext parsedLrc
                    // Plain embedded lyrics -> distribute across track duration evenly
                    val plainLines = embedded.lines().map { it.trim() }.filter { it.isNotEmpty() }
                    if (plainLines.isNotEmpty()) {
                        val step = (song.durationMs.coerceAtLeast(1000L)) / plainLines.size
                        return@withContext plainLines.mapIndexed { idx, line ->
                            LyricLine(timestampMs = idx * step, text = line)
                        }
                    }
                }
            }
        }
        emptyList()
    }

    fun parseLrcText(raw: String): List<LyricLine> {
        val result = mutableListOf<LyricLine>()
        var offsetMs = 0L

        raw.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach

            if (trimmed.startsWith("[offset:", ignoreCase = true) && trimmed.endsWith("]")) {
                offsetMs = trimmed.substring(8, trimmed.length - 1).trim().toLongOrNull() ?: 0L
                return@forEach
            }

            val matcher = lrcLinePattern.matcher(trimmed)
            val timestamps = mutableListOf<Long>()
            var lastMatchEnd = 0
            var foundAny = false
            while (matcher.find()) {
                if (matcher.start() != lastMatchEnd && foundAny) break
                val min = matcher.group(1)?.toLongOrNull() ?: 0L
                val sec = matcher.group(2)?.toLongOrNull() ?: 0L
                val fracStr = matcher.group(3) ?: "0"
                val fracMs = when (fracStr.length) {
                    1 -> fracStr.toLong() * 100
                    2 -> fracStr.toLong() * 10
                    else -> fracStr.take(3).toLongOrNull() ?: 0L
                }
                timestamps.add((min * 60_000L + sec * 1_000L + fracMs + offsetMs).coerceAtLeast(0L))
                lastMatchEnd = matcher.end()
                foundAny = true
            }
            if (foundAny) {
                val lyricText = trimmed.substring(lastMatchEnd).trim()
                if (lyricText.isNotEmpty()) {
                    timestamps.forEach { ts ->
                        result.add(LyricLine(timestampMs = ts, text = lyricText))
                    }
                }
            }
        }
        return result.sortedBy { it.timestampMs }
    }

    /**
     * Minimal zero-dependency ID3v2.3 / v2.4 USLT frame reader for embedded lyrics.
     */
    private fun extractEmbeddedId3Lyrics(file: File): String? {
        if (file.length() < 16) return null
        RandomAccessFile(file, "r").use { raf ->
            val header = ByteArray(10)
            raf.readFully(header)
            if (header[0] != 'I'.code.toByte() || header[1] != 'D'.code.toByte() || header[2] != '3'.code.toByte()) {
                return null
            }
            val majorVersion = header[3].toInt() and 0xFF
            if (majorVersion !in 3..4) return null

            val tagSize = syncSafeInt(header, 6)
            val maxRead = tagSize.coerceAtMost(2 * 1024 * 1024) // cap at 2MB header scan
            val endPos = (10 + maxRead).toLong().coerceAtMost(file.length())

            while (raf.filePointer + 10 <= endPos) {
                val frameHeader = ByteArray(10)
                raf.readFully(frameHeader)
                val frameId = String(frameHeader, 0, 4, Charsets.ISO_8859_1)
                if (frameId.all { it == '\u0000' }) break

                val frameSize = if (majorVersion == 4) {
                    syncSafeInt(frameHeader, 4)
                } else {
                    ((frameHeader[4].toInt() and 0xFF) shl 24) or
                        ((frameHeader[5].toInt() and 0xFF) shl 16) or
                        ((frameHeader[6].toInt() and 0xFF) shl 8) or
                        (frameHeader[7].toInt() and 0xFF)
                }
                if (frameSize <= 0 || raf.filePointer + frameSize > endPos) break

                if (frameId == "USLT") {
                    val data = ByteArray(frameSize)
                    raf.readFully(data)
                    return decodeUsltFrame(data)
                } else {
                    raf.seek(raf.filePointer + frameSize)
                }
            }
        }
        return null
    }

    private fun decodeUsltFrame(data: ByteArray): String? {
        if (data.size < 5) return null
        val encodingByte = data[0].toInt() and 0xFF
        val charset: Charset = when (encodingByte) {
            1 -> Charsets.UTF_16
            2 -> Charsets.UTF_16BE
            3 -> Charsets.UTF_8
            else -> Charsets.ISO_8859_1
        }
        // Bytes 1..3 are language code; skip null-terminated content descriptor
        var pos = 4
        if (encodingByte == 1 || encodingByte == 2) {
            while (pos + 1 < data.size) {
                if (data[pos].toInt() == 0 && data[pos + 1].toInt() == 0) {
                    pos += 2
                    break
                }
                pos += 2
            }
        } else {
            while (pos < data.size) {
                if (data[pos].toInt() == 0) {
                    pos += 1
                    break
                }
                pos++
            }
        }
        if (pos >= data.size) return null
        return String(data, pos, data.size - pos, charset).trim()
    }

    private fun syncSafeInt(bytes: ByteArray, offset: Int): Int {
        return ((bytes[offset].toInt() and 0x7F) shl 21) or
            ((bytes[offset + 1].toInt() and 0x7F) shl 14) or
            ((bytes[offset + 2].toInt() and 0x7F) shl 7) or
            (bytes[offset + 3].toInt() and 0x7F)
    }
}
