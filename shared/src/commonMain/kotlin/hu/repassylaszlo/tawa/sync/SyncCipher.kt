package hu.repassylaszlo.tawa.sync

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.Base64
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

private const val SECRET_BYTES = 32
private const val NONCE_BYTES = 12
private const val TAG_BITS = 128
private const val MAC = "HmacSHA256"

/** What the QR code says before the secret. A later kind of pairing would have another number. */
private const val CODE_PREFIX = "tawa-sync:1:"

/** The secret the devices share, from which everything else comes. */
class SyncSecret private constructor(private val bytes: ByteArray) {
    /** The text of the QR code. */
    val code: String get() = CODE_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

    /** Where they meet on the relay, which cannot work the secret out from it. */
    val room: String get() = derive("room").toHex()

    /** Encrypts [message], so that the relay can neither read nor change it. */
    fun seal(message: ByteArray): ByteArray {
        val nonce = ByteArray(NONCE_BYTES).also { SecureRandom().nextBytes(it) }
        val packed = ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(message) } }
        return nonce + cipher(Cipher.ENCRYPT_MODE, nonce).doFinal(packed.toByteArray())
    }

    /** Throws [GeneralSecurityException] if [sealed] was not made with this secret. */
    fun open(sealed: ByteArray): ByteArray {
        if (sealed.size < NONCE_BYTES) throw GeneralSecurityException("Too short")
        val packed = cipher(Cipher.DECRYPT_MODE, sealed.copyOf(NONCE_BYTES))
            .doFinal(sealed, NONCE_BYTES, sealed.size - NONCE_BYTES)
        return GZIPInputStream(ByteArrayInputStream(packed)).use { it.readBytes() }
    }

    private fun cipher(mode: Int, nonce: ByteArray): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(derive("key"), "AES"), GCMParameterSpec(TAG_BITS, nonce))
        }

    private fun derive(purpose: String): ByteArray = Mac.getInstance(MAC).run {
        init(SecretKeySpec(bytes, MAC))
        doFinal("tawa-sync $purpose".toByteArray())
    }

    companion object {
        fun random() = SyncSecret(ByteArray(SECRET_BYTES).also { SecureRandom().nextBytes(it) })

        /** `null` if [text] is not the text of a Tawa QR code. A mail or a chat may have broken it into lines. */
        fun parse(text: String): SyncSecret? {
            val code = text.filterNot(Char::isWhitespace)
            if (!code.startsWith(CODE_PREFIX)) return null
            return try {
                Base64.getUrlDecoder().decode(code.removePrefix(CODE_PREFIX))
                    .takeIf { it.size == SECRET_BYTES }?.let(::SyncSecret)
            } catch (_: IllegalArgumentException) {
                null
            }
        }
    }
}
