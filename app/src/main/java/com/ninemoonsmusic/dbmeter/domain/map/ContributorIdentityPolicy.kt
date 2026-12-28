package com.ninemoonsmusic.dbmeter.domain.map

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Generates and derives rotating, install-scoped anonymous contributor hashes.
 *
 * Security invariant: toggling contribution off and back on must NOT clear or rotate the
 * underlying install salt, preventing a single device from forging multiple contributor_hash
 * identities to bypass the >= 3 distinct contributor threshold.
 */
object ContributorIdentityPolicy {
    private const val SALT_BYTE_LENGTH = 32 // 256-bit salt
    private const val MILLIS_PER_DAY = 86_400_000L
    private const val DAYS_PER_ROTATION_BUCKET = 7L
    private val secureRandom = SecureRandom()

    fun generateSalt(): String {
        val bytes = ByteArray(SALT_BYTE_LENGTH)
        secureRandom.nextBytes(bytes)
        return bytes.toHexString()
    }

    fun currentWeekBucket(nowMs: Long = System.currentTimeMillis()): Long {
        val epochDay = Math.floorDiv(nowMs, MILLIS_PER_DAY)
        return Math.floorDiv(epochDay, DAYS_PER_ROTATION_BUCKET)
    }

    fun computeContributorHash(
        salt: String,
        weekBucket: Long = currentWeekBucket()
    ): String {
        require(salt.isNotBlank()) { "Contributor salt must not be blank." }
        val payload = "$salt:$weekBucket".toByteArray(Charsets.UTF_8)
        val digest = MessageDigest.getInstance("SHA-256").digest(payload)
        return digest.toHexString()
    }

    private fun ByteArray.toHexString(): String {
        val chars = CharArray(size * 2)
        val hexDigits = "0123456789abcdef"
        for (i in indices) {
            val b = this[i].toInt() and 0xFF
            chars[i * 2] = hexDigits[b ushr 4]
            chars[i * 2 + 1] = hexDigits[b and 0x0F]
        }
        return String(chars)
    }
}
