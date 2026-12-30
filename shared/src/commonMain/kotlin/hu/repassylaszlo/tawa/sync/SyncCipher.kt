package hu.repassylaszlo.tawa.sync

import dev.whyoleg.cryptography.CryptographyProvider
import dev.whyoleg.cryptography.algorithms.AES
import dev.whyoleg.cryptography.algorithms.HMAC
import dev.whyoleg.cryptography.algorithms.SHA256
import dev.whyoleg.cryptography.random.CryptographyRandom
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

private const val SECRET_BYTES = 32

/** What the QR code says before the secret. A later kind of pairing would have another number. */
private const val CODE_PREFIX = "tawa-sync:1:"

private val PROVIDER = CryptographyProvider.Default

/** Raised when a message is not made with this secret, or is damaged. Nothing of it is taken over then. */
class UnreadableMessage(cause: Throwable? = null) : Exception("The message cannot be read with this code", cause)

/** The secret the devices share, from which everything else comes. */
@OptIn(ExperimentalEncodingApi::class)
class SyncSecret private constructor(private val bytes: ByteArray) {
    /** The text of the QR code. */
    val code: String get() = CODE_PREFIX + Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(bytes)

    /** Where they meet on the relay, which cannot work the secret out from it. */
    suspend fun room(): String = derive("room").toHex()

    /** Encrypts [message], so that the relay can neither read nor change it. */
    suspend fun seal(message: ByteArray): ByteArray = cipher().encrypt(plaintext = gzip(message))

    /** Throws [UnreadableMessage] if [sealed] was not made with this secret. */
    @Suppress("TooGenericExceptionCaught") // Each platform fails with its own type.
    suspend fun open(sealed: ByteArray): ByteArray {
        val packed = try {
            cipher().decrypt(ciphertext = sealed)
        } catch (failure: Exception) {
            throw UnreadableMessage(failure)
        }
        return try {
            gunzip(packed)
        } catch (failure: Exception) {
            throw UnreadableMessage(failure)
        }
    }

    /** The output of AES-GCM is the nonce, the ciphertext and the tag, in that order. */
    private suspend fun cipher() = PROVIDER.get(AES.GCM).keyDecoder()
        .decodeFromByteArray(AES.Key.Format.RAW, derive("key")).cipher()

    private suspend fun derive(purpose: String): ByteArray {
        val key = PROVIDER.get(HMAC).keyDecoder(SHA256).decodeFromByteArray(HMAC.Key.Format.RAW, bytes)
        return key.signatureGenerator().generateSignature("tawa-sync $purpose".encodeToByteArray())
    }

    companion object {
        suspend fun random() = SyncSecret(CryptographyRandom.nextBytes(SECRET_BYTES))

        /** `null` if [text] is not the text of a Tawa QR code. A mail or a chat may have broken it into lines. */
        @OptIn(ExperimentalEncodingApi::class)
        fun parse(text: String): SyncSecret? {
            val code = text.filterNot(Char::isWhitespace)
            if (!code.startsWith(CODE_PREFIX)) return null
            return try {
                Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)
                    .decode(code.removePrefix(CODE_PREFIX))
                    .takeIf { it.size == SECRET_BYTES }?.let(::SyncSecret)
            } catch (_: IllegalArgumentException) {
                null
            }
        }
    }
}
