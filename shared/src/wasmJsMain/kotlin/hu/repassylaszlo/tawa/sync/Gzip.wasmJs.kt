@file:OptIn(ExperimentalWasmJsInterop::class)
@file:Suppress("UnusedParameter") // detekt does not see the parameters used in js() bodies.

package hu.repassylaszlo.tawa.sync

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny
import kotlin.js.Promise
import kotlinx.coroutines.await

// The browser's CompressionStream and DecompressionStream, both in the gzip format as on the other platforms.
internal actual suspend fun gzip(bytes: ByteArray): ByteArray = transform(bytes, compress = true)

internal actual suspend fun gunzip(bytes: ByteArray): ByteArray = transform(bytes, compress = false)

private suspend fun transform(bytes: ByteArray, compress: Boolean): ByteArray {
    val input = newBytes(bytes.size)
    bytes.forEachIndexed { index, byte -> setByte(input, index, byte.toInt()) }
    val output = streamGzip(input, compress).await<JsAny>()
    return ByteArray(byteLength(output)) { index -> byteAt(output, index).toByte() }
}

private fun streamGzip(input: JsAny, compress: Boolean): Promise<JsAny> = js(
    """(async () => {
        const stream = compress
            ? new CompressionStream('gzip')
            : new DecompressionStream('gzip');
        const output = new Blob([input]).stream().pipeThrough(stream);
        return new Uint8Array(await new Response(output).arrayBuffer());
    })()""",
)

private fun newBytes(size: Int): JsAny = js("new Uint8Array(size)")

private fun setByte(bytes: JsAny, index: Int, value: Int): Unit = js("bytes[index] = value")

private fun byteAt(bytes: JsAny, index: Int): Int = js("bytes[index]")

private fun byteLength(bytes: JsAny): Int = js("bytes.length")
