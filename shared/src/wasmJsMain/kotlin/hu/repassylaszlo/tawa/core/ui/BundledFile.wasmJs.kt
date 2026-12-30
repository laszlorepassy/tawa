@file:OptIn(ExperimentalWasmJsInterop::class)
@file:Suppress("UnusedParameter") // detekt does not see the parameters used in js() bodies.

package hu.repassylaszlo.tawa.core.ui

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsString

/**
 * The files of the web build, such as the licences, are copied next to the page (`web/build.gradle.kts`, under the
 * same `/tawa/` path as on the other platforms). The read is synchronous, as the licence screen needs the text while
 * it is composed; it is only ever done for those few files, when the screen is opened.
 */
internal actual fun bundledText(path: String): String? = readSync(path.trimStart('/'))?.toString()

private fun readSync(relativePath: String): JsString? = js(
    """(() => {
        const request = new XMLHttpRequest();
        request.open('GET', new URL(relativePath, document.baseURI).href, false);
        request.send();
        return request.status === 200 ? request.responseText : null;
    })()""",
)
