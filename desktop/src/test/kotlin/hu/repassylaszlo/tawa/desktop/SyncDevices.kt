package hu.repassylaszlo.tawa.desktop

import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
import hu.repassylaszlo.tawa.core.data.entity.SyncItemEntity
import hu.repassylaszlo.tawa.practice.DefaultPractice
import hu.repassylaszlo.tawa.sync.SyncState
import hu.repassylaszlo.tawa.sync.entry
import hu.repassylaszlo.tawa.tracking.InAppEntryStatus
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.TemporaryFolder

/** Two or more whole apps that tell each other what they have, without the relay between them. */
abstract class SyncDevices {
    @get:Rule
    val folder = TemporaryFolder()

    internal fun pair(block: suspend (Device, Device) -> Unit) = group(2) { (one, other) -> block(one, other) }

    internal fun group(size: Int, block: suspend (List<Device>) -> Unit) = runBlocking {
        val clock = Clock()
        val devices = List(size) { Device(TestApp(folder.newFolder(), LocalTime.of(9, 0)), "device$it", clock) }
        try {
            block(devices)
        } finally {
            devices.forEach { it.app.close() }
        }
    }

    /** As over the relay: all say what they have, and answer until they know the same. */
    internal suspend fun meet(vararg devices: Device) {
        var said = devices.map { it.read() }
        var turns = 0
        while (said.toSet().size > 1) {
            check(turns++ < 6) { "They do not come to an agreement" }
            said.forEach { state -> devices.forEach { it.receive(state) } }
            said = devices.map { it.read() }
        }
    }
}

/** One for all devices, and no two things happen at the same moment. */
internal class Clock {
    var time: LocalTime = LocalTime.of(9, 0)
}

internal class Device(val app: TestApp, private val name: String, private val clock: Clock) {
    val graph = app.graph
    val shown get() = app.shown

    suspend fun read() = graph.syncTables.read(name)

    suspend fun receive(theirs: SyncState) = graph.syncTables.receive(theirs, name)

    suspend fun practices(): List<PracticeEntity> = graph.database.practiceDao().findAllSnapshot()

    fun pass() {
        clock.time = clock.time.plusNanos(7_000_000)
        app.time.time = clock.time
    }

    suspend fun add(name: String, vararg times: LocalTime, type: String = "TIMED", offset: Int = 0) {
        pass()
        val id = app.addPractice(name, *times, type = type)
        val dao = graph.database.practiceDao()
        dao.update(checkNotNull(dao.findById(id)).copy(createdAt = app.time.now().toString(), malaOffset = offset))
    }

    /** As at the first start of a version that has it. */
    suspend fun addDefault() {
        pass()
        if (!graph.reminderSettings.onboardingDone.first()) {
            graph.reminderSettings.setOnboardingDone(presetsSkipped = true)
            graph.presetCreator.createDefault()
        }
        DefaultPractice(graph.reminderSettings, graph.presetCreator).addOnce()
        read()
    }

    suspend fun rename(name: String) {
        pass()
        val dao = graph.database.practiceDao()
        dao.update(dao.findAllSnapshot().first().copy(name = name))
        read()
    }

    suspend fun setMantraGoal(mantras: Int?) {
        pass()
        val dao = graph.database.practiceDao()
        dao.update(dao.findAllSnapshot().single().copy(mantraGoal = mantras))
        read()
    }

    suspend fun malas(number: Int, date: LocalDate = TODAY) {
        pass()
        graph.counter.add(mantra(), date, number)
        read()
    }

    suspend fun setDay(total: Int, date: LocalDate = TODAY) {
        pass()
        graph.counter.setDay(mantra(), date, total)
        read()
    }

    suspend fun malasOf(date: LocalDate): Int =
        graph.database.entryDao().findByPracticeAndDate(mantra(), date.toString()).sumOf { it.value ?: 0 }

    /** Answers the first reminder time of the first practice. */
    suspend fun answer(malas: Int) {
        pass()
        val practice = practices().first().id
        val slot = graph.repository.findSlotsFor(practice).first().id
        graph.entryWriter.answerInApp(practice, TODAY, slot, InAppEntryStatus.COMPLETED, value = malas)
        read()
    }

    suspend fun mantras(number: Int) {
        val practice = mantra()
        repeat(kotlin.math.abs(number)) {
            pass()
            if (number > 0) graph.counter.count(practice, TODAY) else graph.counter.stepBack(practice, TODAY)
            // The app looks every second.
            if (it % 20 == 0) read()
        }
        read()
    }

    suspend fun mantraCount(): Int = total() * 108 + loose()

    suspend fun loose(): Int = practices().sumOf { it.looseMantras }

    /** Saves the practice as the editor does; `null` when the field was left alone. */
    suspend fun setEarlier(malas: Int?) {
        pass()
        val repository = graph.repository
        val practice = checkNotNull(repository.findById(mantra()))
        repository.update(practice, repository.findSlotsFor(practice.id), malas)
        read()
    }

    /** As former versions did, which could set the total without touching the days. */
    suspend fun setTotal(malas: Int) {
        pass()
        val row = practices().single()
        graph.database.practiceDao().update(
            row.copy(looseMantras = 0, malaOffset = row.malaOffset + malas - total()),
        )
        read()
    }

    /**
     * Makes the journal and the table what a version that synced single mantras left: [mantras] of each source, which
     * [filled] some of the malas of today.
     */
    suspend fun haveFormerCounts(mantras: Map<String, Int>, filled: Int) {
        val dao = graph.database.syncDao()
        val items = dao.findItems()
        val practice = items.single { it.kind == "PRACTICE" }.practice
        val day = items.find { it.kind == "DAY" && it.uid == "$TODAY/device0" }
        fun row(kind: String, uid: String, content: String) =
            SyncItemEntity(kind, practice, uid, atEpochMs = 0, content, aliasOf = null, localId = null)
        dao.deleteItems(items.filter { it.kind == "ORIGIN" })
        dao.saveItems(mantras.map { (source, n) -> row("LOOSE", source, """{"type":"amount","amount":$n}""") })
        dao.saveItems(
            List(filled) {
                val mala = """"value":1,"answeredAt":"${TODAY}T00:00:00Z","source":"IN_APP""""
                row("FILLED", "$it", """{"type":"entry","date":"$TODAY","status":"COMPLETED",$mala}""")
            },
        )
        day?.let {
            val malas = Regex("""\d+""").find(it.content.orEmpty())?.value?.toInt() ?: 0
            dao.saveItems(listOf(it.copy(content = """{"type":"amount","amount":${malas - filled}}""")))
        }
        val row = practices().single()
        val broken = minOf(0, Math.floorDiv(mantras.values.sum(), 108))
        graph.database.practiceDao().update(
            row.copy(looseMantras = Math.floorMod(mantras.values.sum(), 108), malaOffset = row.malaOffset + broken),
        )
    }

    private suspend fun mantra(): Long = practices().first { it.practiceType == "COUNT" }.id

    suspend fun total(): Int = practices().sumOf { practice ->
        practice.malaOffset + app.entries(practice.id).sumOf { it.value ?: 0 }
    }

    suspend fun tick(now: LocalTime = app.time.time) = app.tick(now)

    suspend fun export(): String = graph.exporter.serialize(graph.exporter.buildBackup())

    suspend fun import(text: String) {
        pass()
        graph.importer.replaceAll(graph.importer.parseAndValidate(text))
        read()
    }

    /** Everything but the ids of the rows and the single mantras, which are of this device only. */
    suspend fun dump(): List<String> = practices().map { practice ->
        val slots = graph.database.reminderSlotDao().findByPracticeId(practice.id)
        val minutes = slots.associate { it.id to it.minuteOfDay }
        val entries = app.entries(practice.id).map { it.copy(id = 0, practiceId = 0, slotId = 0) to minutes[it.slotId] }
        listOf(
            practice.copy(id = 0, looseMantras = 0),
            slots.map { it.copy(id = 0, practiceId = 0) }.sortedBy { it.minuteOfDay },
            entries.map { it.toString() }.sorted(),
        ).joinToString("\n")
    }.sorted()
}
