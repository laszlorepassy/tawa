package hu.repassylaszlo.tawa.desktop

import hu.repassylaszlo.tawa.core.data.entity.PracticeEntity
import hu.repassylaszlo.tawa.core.data.entity.ReminderOccurrenceEntity
import hu.repassylaszlo.tawa.practice.PracticePreset
import hu.repassylaszlo.tawa.practice.PresetNames
import hu.repassylaszlo.tawa.sync.SyncKind
import hu.repassylaszlo.tawa.sync.SyncMerge
import hu.repassylaszlo.tawa.sync.SyncState
import hu.repassylaszlo.tawa.sync.entry
import hu.repassylaszlo.tawa.sync.fingerprint
import hu.repassylaszlo.tawa.tracking.InAppEntryStatus
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.TemporaryFolder

private val MALA_KINDS = setOf(SyncKind.LOOSE, SyncKind.DAY, SyncKind.FILLED, SyncKind.ANSWER)

/** Two or more whole apps that tell each other what they have, without the relay between them. */
class SyncTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `both get what the other had, and doing it again changes nothing`() = pair { phone, pc ->
        phone.add("Shiné", LocalTime.of(8, 0))
        pc.add("Vajrasattva", type = "COUNT")
        meet(phone, pc)

        val before = phone.dump()
        assertEquals(listOf("Shiné", "Vajrasattva"), phone.practices().map { it.name }.sorted())
        assertEquals(before, pc.dump())
        repeat(3) { meet(phone, pc) }
        assertEquals(before, phone.dump())
        assertEquals(before, pc.dump())
    }

    @Test
    fun `malas said on both add up`() = pair { phone, pc ->
        phone.add("Mantra", type = "COUNT", offset = 100)
        meet(phone, pc)
        phone.malas(2)
        pc.malas(3)
        repeat(3) { meet(phone, pc) }
        assertEquals(105, phone.total())
        assertEquals(105, pc.total())
    }

    @Test
    fun `single mantras of both add up to a mala`() = pair { phone, pc ->
        phone.add("Mantra", type = "COUNT")
        meet(phone, pc)
        phone.mantras(60)
        pc.mantras(60)
        repeat(3) { meet(phone, pc) }
        for (app in listOf(phone, pc)) {
            assertEquals(1, app.total())
            assertEquals(12, app.practices().single().looseMantras)
        }
        phone.mantras(-1)
        pc.mantras(5)
        meet(phone, pc)
        assertEquals(listOf(16, 16), listOf(phone, pc).map { it.practices().single().looseMantras })
    }

    @Test
    fun `a mala both took back one mantra from is taken back once`() = pair { phone, pc ->
        phone.add("Mantra", type = "COUNT")
        phone.malas(5)
        phone.mantras(1)
        meet(phone, pc)
        phone.mantras(-1)
        pc.mantras(-1)
        meet(phone, pc)
        for (app in listOf(phone, pc)) {
            assertEquals(5 * 108 - 1, app.total() * 108 + app.practices().single().looseMantras)
        }
    }

    @Test
    fun `what is deleted on one goes from the other`() = pair { phone, pc ->
        phone.add("Stays", LocalTime.of(8, 0), LocalTime.of(9, 0))
        phone.add("Goes", LocalTime.of(8, 0))
        meet(phone, pc)
        pc.graph.repository.delete(pc.practices().single { it.name == "Goes" }.id)
        val stays = phone.practices().single { it.name == "Stays" }
        val slot = phone.graph.repository.findSlotsFor(stays.id).first()
        phone.graph.repository.deleteSlot(stays.id, slot.id)
        meet(phone, pc)
        assertEquals(phone.dump(), pc.dump())
        assertEquals(listOf("Stays"), phone.practices().map { it.name })
        val slots = pc.graph.repository.findSlotsFor(pc.practices().single().id)
        assertEquals(listOf(9 * 60), slots.map { it.minuteOfDay })
    }

    @Test
    fun `the later change of the same thing wins, and changes of two things both stay`() = pair { phone, pc ->
        phone.add("Name", LocalTime.of(8, 0), LocalTime.of(9, 0))
        meet(phone, pc)
        phone.rename("Earlier")
        pc.rename("Later")
        val practice = phone.practices().single()
        // The two reminders trade times.
        val slots = phone.graph.repository.findSlotsFor(practice.id)
        val traded = slots.zip(slots.reversed()) { one, other -> one.copy(minuteOfDay = other.minuteOfDay) }
        val dao = phone.graph.database.reminderSlotDao()
        val rows = dao.findByPracticeId(practice.id)
        dao.update(rows[0].copy(minuteOfDay = 1))
        dao.update(rows[1].copy(minuteOfDay = traded[1].minuteOfDay, enabled = false))
        dao.update(rows[0].copy(minuteOfDay = traded[0].minuteOfDay))
        meet(phone, pc)
        assertEquals("Later", phone.practices().single().name)
        assertEquals(phone.dump(), pc.dump())
        assertEquals(
            listOf(8 * 60 to false, 9 * 60 to true),
            pc.graph.repository.findSlotsFor(pc.practices().single().id).map { it.minuteOfDay to it.enabled },
        )
    }

    @Test
    fun `the same ready-made practice on both becomes one`() = pair { phone, pc ->
        phone.graph.presetCreator.create(setOf(PracticePreset.TAWA, PracticePreset.AVALOKITESHVARA))
        pc.pass()
        pc.graph.presetCreator.create(setOf(PracticePreset.TAWA, PracticePreset.AVALOKITESHVARA))
        val number = phone.practices().size
        phone.malas(1)
        phone.mantras(10)
        pc.malas(2)
        pc.mantras(20)
        meet(phone, pc)
        assertEquals(phone.dump(), pc.dump())
        assertEquals(number, phone.practices().size)
        assertEquals(3, phone.total())
        assertEquals(30, phone.practices().single { it.practiceType == "COUNT" }.looseMantras)
    }

    @Test
    fun `a backup of the phone in the PC is not counted twice`() = pair { phone, pc ->
        phone.add("Mantra", LocalTime.of(20, 0), type = "COUNT", offset = 50)
        phone.malas(4)
        phone.mantras(30)
        pc.import(phone.export())
        pc.malas(1)
        meet(phone, pc)
        assertEquals(phone.dump(), pc.dump())
        assertEquals(55, phone.total())
        assertEquals(30, phone.practices().single().looseMantras)
    }

    @Test
    fun `an import while paired replaces the data of both`() = pair { phone, pc ->
        phone.add("Mantra", type = "COUNT")
        phone.malas(4)
        val backup = phone.export()
        meet(phone, pc)
        phone.malas(7)
        pc.add("Another")
        meet(phone, pc)
        pc.import(backup)
        repeat(2) { meet(phone, pc) }
        assertEquals(phone.dump(), pc.dump())
        assertEquals(4, phone.total())
        assertEquals(listOf("Mantra"), phone.practices().map { it.name })
    }

    @Test
    fun `a reminder answered on the phone goes from the screen of the PC, and comes back with the answer`() =
        pair { phone, pc ->
            phone.add("Shiné", LocalTime.of(10, 0))
            meet(phone, pc)
            pc.tick()
            pc.tick(LocalTime.of(10, 0))
            assertEquals(listOf("Shiné"), pc.shown)
            val practice = phone.practices().single().id
            val slot = phone.graph.repository.findSlotsFor(practice).single().id
            phone.graph.entryWriter.answerInApp(practice, TODAY, slot, InAppEntryStatus.COMPLETED)
            meet(phone, pc)
            assertEquals(emptyList(), pc.shown)
            assertEquals("RESOLVED", pc.graph.database.syncDao().findOccurrences().single { it.isToday() }.state)
            phone.graph.entryWriter.clearAnswer(practice, TODAY, slot)
            meet(phone, pc)
            assertEquals("FIRED", pc.graph.database.syncDao().findOccurrences().single { it.isToday() }.state)
        }

    @Test
    fun `what one device heard from another reaches a third one`() = group(3) { (a, b, c) ->
        a.add("Mantra", LocalTime.of(20, 0), type = "COUNT")
        a.add("Goes")
        meet(a, b, c)
        a.malas(2)
        a.mantras(60)
        a.graph.repository.delete(a.practices().single { it.name == "Goes" }.id)
        c.mantras(70)
        meet(a, b)
        // a is off from here on.
        meet(b, c)
        assertEquals(b.dump(), c.dump())
        assertEquals(3, c.total())
        assertEquals(22, c.practices().single().looseMantras)
        meet(c, a)
        meet(a, b, c)
        assertEquals(listOf(b.dump(), b.dump()), listOf(a.dump(), c.dump()))
        assertEquals(3, a.total())
    }

    @Test
    fun `single mantras that three devices put together fill their mala once`() = group(3) { (a, b, c) ->
        a.add("Mantra", type = "COUNT")
        meet(a, b, c)
        listOf(a, b, c).forEach { it.mantras(50) }
        // a and c each find out about the full mala with b, apart from each other.
        val old = b.read()
        a.receive(old)
        c.receive(old)
        a.receive(c.read())
        c.receive(a.read())
        meet(a, b, c)
        for (device in listOf(a, b, c)) {
            assertEquals(1, device.total())
            assertEquals(42, device.practices().single().looseMantras)
        }
    }

    @Test
    fun `a device that joins later or again brings only what is new`() = group(4) { devices ->
        val (a, b, c) = devices
        val again = devices.last()
        a.add("Mantra", LocalTime.of(20, 0), type = "COUNT", offset = 10)
        meet(a, b, c)
        a.mantras(60)
        b.mantras(60)
        c.malas(3)
        meet(a, b, c)
        // c was disconnected and joined again: the same tables, but a new name and no journal.
        again.import(c.export())
        again.malas(1)
        again.mantras(5)
        b.malas(1)
        b.mantras(2)
        meet(again, a)
        meet(b, a)
        meet(a, b, again)
        assertEquals(listOf(a.dump(), a.dump()), listOf(b.dump(), again.dump()))
        assertEquals(1, a.practices().size)
        assertEquals(10 + 1 + 3 + 1 + 1, a.total())
        assertEquals(12 + 5 + 2, a.practices().single().looseMantras)
    }

    @Test
    fun `a practice deleted while a device was disconnected comes back with that device`() = group(3) { (a, b, again) ->
        a.add("Mantra", type = "COUNT")
        a.malas(2)
        meet(a, b)
        again.import(b.export())
        a.graph.repository.delete(a.practices().single().id)
        meet(a, b)
        assertEquals(0, b.practices().size)
        meet(again, a, b)
        assertEquals(listOf(2, 2, 2), listOf(a, b, again).map { it.total() })
    }

    @Test
    fun `the same ready-made practice on four devices becomes one`() = group(4) { devices ->
        for (device in devices) {
            device.pass()
            device.graph.presetCreator.create(setOf(PracticePreset.TAWA, PracticePreset.AVALOKITESHVARA))
            device.malas(1)
            device.mantras(30)
        }
        val number = devices[0].practices().size
        meet(devices[0], devices[1])
        meet(devices[2], devices[3])
        meet(devices[1], devices[2])
        meet(devices[3], devices[0])
        meet(*devices.toTypedArray())
        for (device in devices) {
            assertEquals(devices[0].dump(), device.dump())
            assertEquals(number, device.practices().size)
            assertEquals(5, device.total())
            assertEquals(12, device.practices().single { it.practiceType == "COUNT" }.looseMantras)
        }
    }

    @Test
    fun `an answer whose reminder time was deleted elsewhere is kept once`() = group(3) { (a, b, c) ->
        a.add("Mantra", LocalTime.of(8, 0), type = "COUNT")
        meet(a, b, c)
        a.answer(2)
        meet(a, b, c)
        val practice = a.practices().single().id
        a.pass()
        a.graph.repository.deleteSlot(practice, a.graph.repository.findSlotsFor(practice).single().id)
        a.read()
        b.answer(3)
        meet(b, c)
        meet(c, a)
        meet(a, b, c)
        assertEquals(listOf(3, 3, 3), listOf(a, b, c).map { it.total() })
        assertEquals(a.dump(), b.dump())
    }

    @Test
    fun `mantras taken back from the same malas on two devices are missing once each`() = group(3) { (a, b, c) ->
        a.add("Mantra", type = "COUNT")
        a.malas(3)
        meet(a, b, c)
        a.mantras(-1)
        b.mantras(-110)
        c.mantras(-2)
        meet(a, b)
        meet(b, c)
        meet(a, b, c)
        for (device in listOf(a, b, c)) assertEquals(3 * 108 - 113, device.mantraCount())
    }

    @Test
    fun `whatever the devices do, they agree and no mantra is lost or doubled`() {
        for (seed in 1..25) {
            group(2 + seed % 4) { devices ->
                val random = Random(seed)
                devices[0].add("Mantra", LocalTime.of(20, 0), type = "COUNT", offset = 1_000)
                meet(*devices.toTypedArray())
                var mantras = 1_000 * 108
                repeat(80) { step ->
                    val device = devices.random(random)
                    val before = device.mantraCount()
                    when (random.nextInt(9)) {
                        0 -> device.malas(random.nextInt(1, 5), TODAY.minusDays(random.nextLong(3)))
                        5 -> device.setDay(random.nextInt(0, 8), TODAY.minusDays(random.nextLong(3)))
                        1, 2 -> device.mantras(random.nextInt(1, 90))
                        3 -> device.mantras(-random.nextInt(1, 40))
                        4 -> device.rename("Mantra $step")
                    }
                    mantras += device.mantraCount() - before
                    when (random.nextInt(6)) {
                        0, 1 -> (devices - device).random(random).receive(device.read())
                        2 -> meet(device, (devices - device).random(random))
                    }
                }
                meet(*devices.toTypedArray())
                for (device in devices) {
                    assertEquals(devices[0].dump(), device.dump(), "seed $seed")
                    assertEquals(mantras, device.mantraCount(), "seed $seed")
                }
            }
        }
    }

    @Test
    fun `malas of an earlier day add up on that day`() = group(3) { (a, b, c) ->
        val earlier = TODAY.minusDays(20)
        a.add("Mantra", type = "COUNT")
        meet(a, b, c)
        a.malas(2, earlier)
        b.malas(3, earlier)
        c.malas(1)
        meet(a, b)
        meet(b, c)
        meet(a, b, c)
        for (device in listOf(a, b, c)) {
            assertEquals(5, device.malasOf(earlier))
            assertEquals(1, device.malasOf(TODAY))
            assertEquals(6, device.total())
        }
    }

    @Test
    fun `a day that was changed is the same everywhere, also below what the reminders were answered with`() =
        group(3) { (a, b, c) ->
            a.add("Mantra", LocalTime.of(8, 0), type = "COUNT")
            meet(a, b, c)
            a.answer(4)
            b.malas(3)
            meet(a, b, c)
            assertEquals(7, c.malasOf(TODAY))
            for (malas in listOf(9, 5, 2, 0, 6)) {
                c.setDay(malas)
                meet(c, a)
                // c is off, b hears of it from a.
                meet(a, b)
                assertEquals(listOf(malas, malas, malas), listOf(a, b, c).map { it.malasOf(TODAY) })
                assertEquals(a.dump(), b.dump())
                assertEquals(a.dump(), c.dump())
            }
        }

    @Test
    fun `malas have no time finer than the day, neither in the tables nor in what is sent`() = pair { phone, pc ->
        phone.add("Mantra", LocalTime.of(8, 0), type = "COUNT")
        meet(phone, pc)
        phone.answer(2)
        phone.malas(1)
        phone.mantras(60)
        pc.mantras(60)
        pc.malas(1, TODAY.minusDays(3))
        meet(phone, pc)
        val midnight = Regex("""\d{4}-\d\d-\d\dT00:00:00Z""")
        for (device in listOf(phone, pc)) {
            val practice = device.practices().single().id
            val rows = device.app.entries(practice)
            assertEquals(3, rows.size)
            rows.forEach { assertEquals("${it.date}T00:00:00Z", it.answeredAt) }
            assertEquals(listOf(null, null, null), rows.map { it.minuteOfDay })
            val counted = device.read().values.filter { it.key.kind in MALA_KINDS }
            assertEquals(MALA_KINDS, counted.map { it.key.kind }.toSet())
            counted.forEach { item ->
                // The number of the change, or the start of the day with that number.
                assertTrue(item.at % Duration.ofDays(1).toMillis() < 100_000, "a time in $item")
                item.entry?.let { assertTrue(midnight.matches(it.answeredAt), "a time in $item") }
            }
        }
    }

    @Test
    fun `the note of a sitting reaches the others, changes and goes with the later edit`() = group(3) { (a, b, c) ->
        a.add("Shiné", LocalTime.of(8, 0))
        meet(a, b, c)
        val practice = a.practices().single().id
        val slot = a.graph.repository.findSlotsFor(practice).single().id
        a.pass()
        a.graph.entryWriter.answerInApp(practice, TODAY, slot, InAppEntryStatus.COMPLETED, minutes = 5)
        a.graph.entryWriter.addExtra(practice, TODAY, minutes = 10)
        meet(a, b)
        for ((index, note) in listOf("Calm", "Restless", null).withIndex()) {
            val writer = listOf(a, b, a)[index]
            val own = writer.practices().single().id
            val rows = writer.app.entries(own)
            writer.pass()
            rows.forEach { writer.graph.database.entryDao().setNote(own, it.date, it.slotId, note) }
            writer.read()
            meet(a, b)
            meet(b, c)
            for (device in listOf(a, b, c)) {
                val notes = device.app.entries(device.practices().single().id).map { it.note }
                assertEquals(listOf(note, note), notes)
            }
        }
    }

    @Test
    fun `malas and notes survive a backup`() = pair { phone, pc ->
        phone.add("Mantra", LocalTime.of(8, 0), type = "COUNT")
        phone.answer(2)
        phone.malas(3)
        phone.malas(4, TODAY.minusDays(40))
        val practice = phone.practices().single().id
        phone.graph.entryWriter.addExtra(practice, TODAY, minutes = 5)
        phone.app.entries(practice).single { it.value == null }
            .let { phone.graph.database.entryDao().setNote(practice, it.date, it.slotId, "Calm") }
        pc.import(phone.export())
        assertEquals(phone.dump(), pc.dump())
        assertEquals(listOf("Calm"), pc.app.entries(pc.practices().single().id).mapNotNull { it.note })
    }

    @Test
    fun `merging does not depend on the side`() = pair { phone, pc ->
        for (app in listOf(phone, pc)) {
            app.pass()
            app.graph.presetCreator.create(PracticePreset.entries.toSet())
            app.malas(2)
            app.mantras(3)
        }
        val merge = SyncMerge(PresetNames(pc.graph.texts))
        val (one, other) = phone.read() to pc.read()
        val merged = merge.merge(one, other)
        assertEquals(merged.fingerprint(), merge.merge(other, one).fingerprint())
        assertEquals(merged, merge.merge(merged, one))
        assertEquals(merged, merge.merge(other, merged))
        assertEquals(merged, merge.merge(merged, merged))
    }

    private fun pair(block: suspend (Device, Device) -> Unit) = group(2) { (one, other) -> block(one, other) }

    private fun group(size: Int, block: suspend (List<Device>) -> Unit) = runBlocking {
        val clock = Clock()
        val devices = List(size) { Device(TestApp(folder.newFolder(), LocalTime.of(9, 0)), "device$it", clock) }
        try {
            block(devices)
        } finally {
            devices.forEach { it.app.close() }
        }
    }

    /** As over the relay: all say what they have, and answer until they know the same. */
    private suspend fun meet(vararg devices: Device) {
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
private class Clock {
    var time: LocalTime = LocalTime.of(9, 0)
}

private class Device(val app: TestApp, private val name: String, private val clock: Clock) {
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

    suspend fun rename(name: String) {
        pass()
        val dao = graph.database.practiceDao()
        dao.update(dao.findAllSnapshot().first().copy(name = name))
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

    suspend fun mantraCount(): Int = total() * 108 + practices().sumOf { it.looseMantras }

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

    /** Everything but the ids of the rows. */
    suspend fun dump(): List<String> = practices().map { practice ->
        val slots = graph.database.reminderSlotDao().findByPracticeId(practice.id)
        val minutes = slots.associate { it.id to it.minuteOfDay }
        val entries = app.entries(practice.id).map { it.copy(id = 0, practiceId = 0, slotId = 0) to minutes[it.slotId] }
        listOf(
            practice.copy(id = 0),
            slots.map { it.copy(id = 0, practiceId = 0) }.sortedBy { it.minuteOfDay },
            entries.map { it.toString() }.sorted(),
        ).joinToString("\n")
    }.sorted()
}

private fun ReminderOccurrenceEntity.isToday() =
    scheduledDate == TODAY.toString()
