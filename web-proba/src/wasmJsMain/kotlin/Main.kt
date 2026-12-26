@file:OptIn(ExperimentalWasmJsInterop::class)

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeViewport
import androidx.room3.Room
import androidx.sqlite.driver.web.WebWorkerSQLiteDriver
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import org.w3c.dom.Worker

private fun databaseWorker(): Worker =
    js("""new Worker(new URL("proba-worker/worker.js", import.meta.url), { type: "module" })""")

// The rest of the browser side is in browser.js.
private fun report(name: String, json: String): Unit = js("window.proba.report(name, json)")
private fun gong(): Unit = js("window.proba.gong()")
private fun notifyIn(seconds: Int): Unit = js("window.proba.notifyIn(seconds)")

private fun quoted(text: String): String = js("JSON.stringify(text)")

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val database = Room.databaseBuilder<NoteDatabase>("proba.db")
        .setDriver(WebWorkerSQLiteDriver(databaseWorker()))
        .build()
    ComposeViewport("app") {
        MaterialTheme {
            Surface(Modifier.fillMaxSize()) { Page(database.notes()) }
        }
    }
}

@Composable
private fun Page(dao: NoteDao) {
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf<List<Note>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val list = rememberLazyListState()

    fun change(action: suspend () -> Unit) {
        scope.launch {
            try {
                action()
            } catch (e: Exception) {
                error = e.message ?: e.toString()
            }
        }
    }

    LaunchedEffect(Unit) {
        dao.all().catch { error = it.message ?: it.toString() }.collect { notes = it }
    }
    LaunchedEffect(text) { report("text", quoted(text)) }
    LaunchedEffect(notes) { notes?.let { all -> report("notes", all.joinToString(",", "[", "]") { quoted(it.text) }) } }
    LaunchedEffect(error) { error?.let { report("error", quoted(it)) } }
    LaunchedEffect(Unit) { snapshotFlow { list.firstVisibleItemIndex }.collect { report("firstRow", "$it") } }

    Column(Modifier.fillMaxSize().padding(16.dp), Arrangement.spacedBy(12.dp)) {
        Text("Tawa webes próba", style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("Írj ide valamit: árvíztűrő tükörfúrógép") },
            modifier = Modifier.fillMaxWidth().reported("field"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { change { dao.add(Note(text = text)); text = "" } },
                enabled = text.isNotBlank(),
                modifier = Modifier.reported("save"),
            ) { Text("Mentés") }
            OutlinedButton(onClick = { change { dao.clear() } }, Modifier.reported("clear")) { Text("Törlés") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { gong() }, Modifier.reported("gong")) { Text("Gong") }
            Button(onClick = { notifyIn(5) }, Modifier.reported("notify")) { Text("Értesítés 5 mp múlva") }
        }
        error?.let { Text("Hiba: $it", color = MaterialTheme.colorScheme.error) }
        Text(notes?.let { "Mentett jegyzetek: ${it.size}" } ?: "Az adatbázis megnyitása…")
        HorizontalDivider()
        LazyColumn(Modifier.fillMaxWidth().weight(1f).reported("list"), list) {
            items(notes.orEmpty()) { Text("• ${it.text}", Modifier.padding(vertical = 6.dp)) }
            items(200) { Text("${it + 1}. sor a görgetés próbájához", Modifier.padding(vertical = 6.dp)) }
        }
    }
}

/** Tells the tests where the element is, in CSS pixels: the page is one canvas, they could not find it otherwise. */
@Composable
private fun Modifier.reported(name: String): Modifier {
    val density = LocalDensity.current.density
    return onGloballyPositioned {
        val box = it.boundsInWindow()
        report("at_$name", "[${box.center.x / density}, ${box.center.y / density}]")
    }
}
