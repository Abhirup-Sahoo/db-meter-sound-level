package com.ninemoonsmusic.dbmeter.data.map

import com.ninemoonsmusic.dbmeter.domain.map.NoisePlanetAggregator
import com.ninemoonsmusic.dbmeter.domain.map.NoisePlanetZipEntry
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.zip.Inflater

/**
 * Pure JVM helper for reading ZIP Central Directories and single deflated/stored entries
 * from byte arrays obtained via HTTP Range requests, with strict zip-bomb and path-traversal guards.
 */
object ZipRangeReader {

    private const val EOCD_SIG = 0x06054B50
    private const val CD_SIG = 0x02014B50
    private const val LOCAL_HEADER_SIG = 0x04034B50

    const val MAX_CENTRAL_DIR_BYTES = 4 * 1024 * 1024L
    const val MAX_COMPRESSED_ENTRY_BYTES = 4 * 1024 * 1024L
    const val MAX_UNCOMPRESSED_ENTRY_BYTES = 18 * 1024 * 1024L

    data class CentralDirectoryPointer(
        val offset: Long,
        val size: Long,
        val totalEntries: Int
    )

    fun parseEndOfCentralDirectory(tailBytes: ByteArray): CentralDirectoryPointer? {
        if (tailBytes.size < 22) return null
        val buf = ByteBuffer.wrap(tailBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (i in (tailBytes.size - 22) downTo 0) {
            if (buf.getInt(i) == EOCD_SIG) {
                val totalEntries = buf.getShort(i + 10).toInt() and 0xFFFF
                val cdSize = buf.getInt(i + 12).toLong() and 0xFFFFFFFFL
                val cdOffset = buf.getInt(i + 16).toLong() and 0xFFFFFFFFL
                if (cdSize <= 0L || cdSize > MAX_CENTRAL_DIR_BYTES) return null
                return CentralDirectoryPointer(
                    offset = cdOffset,
                    size = cdSize,
                    totalEntries = totalEntries
                )
            }
        }
        return null
    }

    fun parseCentralDirectory(
        cdBytes: ByteArray,
        expectedCountry: String? = null
    ): List<NoisePlanetZipEntry> {
        val entries = ArrayList<NoisePlanetZipEntry>()
        val buf = ByteBuffer.wrap(cdBytes).order(ByteOrder.LITTLE_ENDIAN)
        var pos = 0
        while (pos + 46 <= cdBytes.size) {
            if (buf.getInt(pos) != CD_SIG) break
            val method = buf.getShort(pos + 10).toInt() and 0xFFFF
            val modDate = buf.getShort(pos + 14).toInt() and 0xFFFF
            val compSize = buf.getInt(pos + 20).toLong() and 0xFFFFFFFFL
            val uncompSize = buf.getInt(pos + 24).toLong() and 0xFFFFFFFFL
            val nameLen = buf.getShort(pos + 28).toInt() and 0xFFFF
            val extraLen = buf.getShort(pos + 30).toInt() and 0xFFFF
            val commentLen = buf.getShort(pos + 32).toInt() and 0xFFFF
            val localOffset = buf.getInt(pos + 42).toLong() and 0xFFFFFFFFL

            val nameStart = pos + 46
            val nextPos = nameStart + nameLen + extraLen + commentLen
            if (nextPos > cdBytes.size || nameStart + nameLen > cdBytes.size) break

            val fileName = String(cdBytes, nameStart, nameLen, Charsets.UTF_8)
            pos = nextPos

            if (method != 0 && method != 8) continue
            val parsed = NoisePlanetAggregator.parseEntryMetadata(fileName) ?: continue
            val year = ((modDate shr 9) and 0x7F) + 1980
            val month = (modDate shr 5) and 0x0F
            val day = modDate and 0x1F
            val dateStr = if (year in 2000..2100 && month in 1..12 && day in 1..31) {
                String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
            } else {
                ""
            }

            entries.add(
                NoisePlanetZipEntry(
                    fileName = fileName,
                    country = expectedCountry?.takeIf { it.isNotBlank() } ?: parsed.country,
                    stateName = parsed.stateName,
                    districtName = parsed.districtName,
                    kind = parsed.kind,
                    compressionMethod = method,
                    compressedSize = compSize,
                    uncompressedSize = uncompSize,
                    localHeaderOffset = localOffset,
                    entryDate = dateStr
                )
            )
        }
        return entries
    }

    /**
     * Parses a local file header (first >= 30 bytes at [NoisePlanetZipEntry.localHeaderOffset])
     * and returns the byte offset where compressed payload starts.
     */
    fun parseLocalDataOffset(headerBytes: ByteArray, localHeaderOffset: Long): Long? {
        if (headerBytes.size < 30) return null
        val buf = ByteBuffer.wrap(headerBytes).order(ByteOrder.LITTLE_ENDIAN)
        if (buf.getInt(0) != LOCAL_HEADER_SIG) return null
        val nameLen = buf.getShort(26).toInt() and 0xFFFF
        val extraLen = buf.getShort(28).toInt() and 0xFFFF
        return localHeaderOffset + 30L + nameLen + extraLen
    }

    /**
     * Safely inflates a single entry payload (stored or raw DEFLATE) with a strict output cap.
     */
    fun decompressEntry(
        payloadBytes: ByteArray,
        compressionMethod: Int,
        maxOutputBytes: Long = MAX_UNCOMPRESSED_ENTRY_BYTES
    ): Result<ByteArray> = runCatching {
        when (compressionMethod) {
            0 -> {
                require(payloadBytes.size.toLong() <= maxOutputBytes) { "Entry exceeded max size" }
                payloadBytes
            }
            8 -> {
                val inflater = Inflater(true)
                try {
                    inflater.setInput(payloadBytes)
                    val out = ByteArrayOutputStream(minOf(payloadBytes.size * 6, 131_072))
                    val buffer = ByteArray(8192)
                    var total = 0L
                    while (!inflater.finished()) {
                        val count = inflater.inflate(buffer)
                        if (count == 0) {
                            if (inflater.needsInput() || inflater.needsDictionary()) break
                        } else {
                            total += count
                            require(total <= maxOutputBytes) { "Decompressed entry exceeded safety cap" }
                            out.write(buffer, 0, count)
                        }
                    }
                    out.toByteArray()
                } finally {
                    inflater.end()
                }
            }
            else -> error("Unsupported ZIP compression method: $compressionMethod")
        }
    }
}
