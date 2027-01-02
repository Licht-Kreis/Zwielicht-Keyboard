package com.metrowin.keyboard.backup

import android.content.Context
import java.io.*
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Version 1 wraps an ordinary backup. Nothing reaches the ZIP reader until authentication succeeds. */
internal object LockedBackup {
    private val magic = "ZWKBENC1".toByteArray(Charsets.US_ASCII)
    private const val SALT = 16
    private const val NONCE = 12
    private const val TAG = 16
    // Bound the in-memory authenticated message, including for documents of unknown length.
    private const val MAX_ZIP = 16 * 1024 * 1024
    class TooLarge : IOException()

    fun matches(input: InputStream): Boolean = magic.all { input.read() == it.toInt() }

    private class BoundedBuffer(private val limit: Int) : ByteArrayOutputStream() {
        override fun write(b: Int) {
            if (count >= limit) throw TooLarge()
            super.write(b)
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            if (len > limit - count) throw TooLarge()
            super.write(b, off, len)
        }

        fun finish(cipher: Cipher): ByteArray = cipher.doFinal(buf, 0, count)
        fun erase() = buf.fill(0)
    }

    private fun cipher(mode: Int, password: CharArray, salt: ByteArray, nonce: ByteArray): Cipher {
        val spec = PBEKeySpec(password, salt, 600_000, 256)
        val bytes = try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally { spec.clearPassword() }
        return try {
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(mode, SecretKeySpec(bytes, "AES"), GCMParameterSpec(TAG * 8, nonce))
                updateAAD(magic)
            }
        } finally { bytes.fill(0) }
    }

    fun export(c: Context, password: CharArray, parts: Set<String>, open: () -> OutputStream) {
        require(password.size >= 12)
        val salt = ByteArray(SALT)
        val nonce = ByteArray(NONCE)
        val random = SecureRandom()
        random.nextBytes(salt)
        random.nextBytes(nonce)
        val zip = BoundedBuffer(MAX_ZIP)
        val encrypted = try {
            Backup.write(c, zip, parts)
            zip.finish(cipher(Cipher.ENCRYPT_MODE, password, salt, nonce))
        } finally { zip.erase() }
        open().use {
            it.write(magic)
            it.write(salt)
            it.write(nonce)
            it.write(encrypted)
        }
    }

    fun restore(c: Context, input: InputStream, password: CharArray): Int {
        val source = DataInputStream(input)
        if (!matches(source)) throw Backup.Invalid("Unknown encrypted backup")
        val salt = ByteArray(SALT).also { source.readFully(it) }
        val nonce = ByteArray(NONCE).also { source.readFully(it) }
        val encrypted = BoundedBuffer(MAX_ZIP + TAG)
        source.copyTo(encrypted)
        val zip = encrypted.finish(cipher(Cipher.DECRYPT_MODE, password, salt, nonce))
        return try { Backup.restore(c, zip.inputStream()) } finally { zip.fill(0) }
    }
}
