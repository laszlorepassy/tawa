package hu.repassylaszlo.tawa.desktop

import hu.repassylaszlo.tawa.core.data.entity.ReminderOccurrenceEntity
import hu.repassylaszlo.tawa.domain.minusDays
import hu.repassylaszlo.tawa.practice.PracticePreset
import hu.repassylaszlo.tawa.practice.PresetNames
import hu.repassylaszlo.tawa.reminding.SetupChoices
import hu.repassylaszlo.tawa.reminding.SittingText
import hu.repassylaszlo.tawa.sync.SyncKind
import hu.repassylaszlo.tawa.sync.SyncMerge
import hu.repassylaszlo.tawa.sync.entry
import hu.repassylaszlo.tawa.sync.fingerprint
import hu.repassylaszlo.tawa.tracking.InAppEntryStatus
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalTime

private val MALA_KINDS = setOf(SyncKind.DAY, SyncKind.ANSWER)

class SyncTest : SyncDevices() {
    @Test
    fun `both get what the other had, and doing it again changes nothing`() = pair { phone, pc ->
        phone.add("Shiné", LocalTime(8, 0))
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
    fun `the prayers go over, and so does taking a wording back`() = pair { phone, pc ->
        phone.add("Shiné")
        meet(phone, pc)
        val key = phone.setupKey()
        phone.graph.sittingSettings.change(key, SetupChoices(opening = true))
        phone.graph.sittingSettings.change(null, SetupChoices(dedication = true))
        phone.graph.sittingSettings.setWording(SittingText.OPENING, "My words")
        meet(phone, pc)

        val there = pc.graph.sittingSettings
        val setup = there.setups.first().of(pc.setupKey())
        assertEquals(true to true, setup.opening to setup.dedication)
        assertEquals("My words", there.wordings.first()[SittingText.OPENING])

        there.setWording(SittingText.OPENING, null)
        meet(phone, pc)
        assertEquals(null, phone.graph.sittingSettings.wordings.first()[SittingText.OPENING])
    }

    @Test
    fun `a practice that two devices turn out to share keeps its prayers`() = pair { phone, pc ->
        phone.add("Shiné")
        pc.pass()
        pc.add("Shiné")
        pc.graph.sittingSettings.change(pc.setupKey(), SetupChoices(opening = true))
        meet(phone, pc)

        assertEquals(phone.setupKey(), pc.setupKey())
        for (device in listOf(phone, pc)) {
            assertTrue(device.graph.sittingSettings.setups.first().of(device.setupKey()).opening)
        }
    }

    private suspend fun Device.setupKey() = Instant.parse(practices().single().createdAt).toString()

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
    fun `the mantra goal goes over, and so does taking it away`() = pair { phone, pc ->
        phone.add("Mantra", type = "COUNT")
        meet(phone, pc)
        phone.setMantraGoal(111_111)
        meet(phone, pc)
        assertEquals(listOf<Int?>(111_111, 111_111), listOf(phone, pc).map { it.practices().single().mantraGoal })
        pc.setMantraGoal(null)
        meet(phone, pc)
        assertEquals(listOf<Int?>(null, null), listOf(phone, pc).map { it.practices().single().mantraGoal })
    }

    @Test
    fun `corrected minutes go over`() = pair { phone, pc ->
        phone.add("Shiné", LocalTime(8, 0))
        phone.answer(malas = 0)
        meet(phone, pc)
        val practice = pc.practices().single().id
        val entry = pc.app.entries(practice).single()
        pc.pass()
        pc.graph.database.entryDao().correctMinutes(practice, entry.date, entry.slotId, 25)
        pc.read()
        meet(phone, pc)
        assertEquals(25, phone.app.entries(phone.practices().single().id).single().minutes)
    }

    @Test
    fun `single mantras stay on their device until they fill a mala`() = pair { phone, pc ->
        phone.add("Mantra", type = "COUNT")
        meet(phone, pc)
        val known = phone.read()
        phone.mantras(60)
        pc.mantras(70)
        // There is nothing to send.
        assertEquals(listOf(known, known), listOf(phone.read(), pc.read()))
        meet(phone, pc)
        assertEquals(listOf(60, 70), listOf(phone, pc).map { it.loose() })
        assertEquals(listOf(0, 0), listOf(phone, pc).map { it.total() })
        phone.mantras(50)
        repeat(3) { meet(phone, pc) }
        assertEquals(listOf(2, 70), listOf(phone, pc).map { it.loose() })
        assertEquals(listOf(1, 1), listOf(phone, pc).map { it.malasOf(TODAY) })
        // The mala is broken again.
        phone.mantras(-3)
        meet(phone, pc)
        assertEquals(listOf(107, 70), listOf(phone, pc).map { it.loose() })
        assertEquals(listOf(0, 0), listOf(phone, pc).map { it.total() })
    }

    @Test
    fun `a new total set on one is that of the other, which keeps its single mantras`() = pair { phone, pc ->
        phone.add("Mantra", type = "COUNT")
        phone.malas(5)
        meet(phone, pc)
        phone.mantras(10)
        pc.mantras(20)
        phone.setTotal(300)
        meet(phone, pc)
        assertEquals(listOf(300, 300), listOf(phone, pc).map { it.total() })
        assertEquals(listOf(0, 20), listOf(phone, pc).map { it.loose() })
    }

    @Test
    fun `earlier malas go over when raised and when lowered, and the days stay`() = pair { phone, pc ->
        phone.add("Mantra", type = "COUNT")
        meet(phone, pc)
        phone.setEarlier(50_000)
        pc.malas(3)
        repeat(2) { meet(phone, pc) }
        assertEquals(listOf(50_003, 50_003), listOf(phone, pc).map { it.total() })
        pc.setEarlier(120)
        phone.setDay(1)
        repeat(2) { meet(phone, pc) }
        for (device in listOf(phone, pc)) {
            assertEquals(120, device.graph.repository.findEarlierMalas(device.practices().single().id))
            assertEquals(1, device.malasOf(TODAY))
        }
        phone.setEarlier(0)
        // A later edit that does not touch them, before the other hears of the change.
        pc.setEarlier(null)
        repeat(2) { meet(phone, pc) }
        assertEquals(listOf(1, 1), listOf(phone, pc).map { it.total() })
    }

    @Test
    fun `a practice deleted on one goes, whatever was done to it on the other`() = group(3) { (a, b, c) ->
        a.add("Mantra", LocalTime(8, 0), type = "COUNT")
        meet(a, b, c)
        a.graph.repository.delete(a.practices().single().id)
        a.read()
        b.rename("Later")
        b.malas(2)
        b.mantras(5)
        meet(b, c)
        meet(c, a)
        meet(a, b, c)
        assertEquals(listOf(0, 0, 0), listOf(a, b, c).map { it.practices().size })
    }

    @Test
    fun `a mala broken for a mantra taken back on one is gone from the other`() = pair { phone, pc ->
        phone.add("Mantra", type = "COUNT")
        phone.malas(5)
        phone.mantras(1)
        meet(phone, pc)
        phone.mantras(-1)
        pc.mantras(-1)
        meet(phone, pc)
        assertEquals(listOf(4, 4), listOf(phone, pc).map { it.total() })
        assertEquals(listOf(0, 107), listOf(phone, pc).map { it.loose() })
    }

    @Test
    fun `what is deleted on one goes from the other`() = pair { phone, pc ->
        phone.add("Stays", LocalTime(8, 0), LocalTime(9, 0))
        phone.add("Goes", LocalTime(8, 0))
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
        phone.add("Name", LocalTime(8, 0), LocalTime(9, 0))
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
        listOf(PracticePreset.TAWA, PracticePreset.AVALOKITESHVARA).forEach { phone.graph.presetCreator.create(it) }
        pc.pass()
        listOf(PracticePreset.TAWA, PracticePreset.AVALOKITESHVARA).forEach { pc.graph.presetCreator.create(it) }
        val number = phone.practices().size
        phone.malas(1)
        phone.mantras(10)
        pc.malas(2)
        pc.mantras(20)
        meet(phone, pc)
        assertEquals(phone.dump(), pc.dump())
        assertEquals(number, phone.practices().size)
        assertEquals(3, phone.total())
        assertEquals(listOf(10, 20), listOf(phone, pc).map { it.loose() })
    }

    @Test
    fun `a backup of the phone in the PC is not counted twice`() = pair { phone, pc ->
        phone.add("Mantra", LocalTime(20, 0), type = "COUNT", offset = 50)
        phone.malas(4)
        phone.mantras(30)
        pc.import(phone.export())
        pc.malas(1)
        meet(phone, pc)
        assertEquals(phone.dump(), pc.dump())
        assertEquals(55, phone.total())
        assertEquals(listOf(30, 30), listOf(phone, pc).map { it.loose() })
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
            phone.add("Shiné", LocalTime(10, 0))
            meet(phone, pc)
            pc.tick()
            pc.tick(LocalTime(10, 0))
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
        a.add("Mantra", LocalTime(20, 0), type = "COUNT")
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
        assertEquals(2, c.total())
        assertEquals(70, c.loose())
        meet(c, a)
        meet(a, b, c)
        assertEquals(listOf(b.dump(), b.dump()), listOf(a.dump(), c.dump()))
        assertEquals(listOf(60, 0, 70), listOf(a, b, c).map { it.loose() })
    }

    @Test
    fun `single mantras of two practices that became one add up to a mala`() = group(3) { (a, b, c) ->
        a.add("Alpha", type = "COUNT")
        b.add("Beta", type = "COUNT")
        c.receive(a.read())
        c.receive(b.read())
        for (practice in c.practices()) repeat(60) { c.graph.counter.count(practice.id, TODAY) }
        b.rename("Alpha")
        meet(a, b)
        repeat(2) { meet(a, b, c) }
        assertEquals(listOf(1, 1, 1), listOf(a, b, c).map { it.practices().size })
        assertEquals(listOf(1, 1, 1), listOf(a, b, c).map { it.total() })
        assertEquals(listOf(0, 0, 12), listOf(a, b, c).map { it.loose() })
    }

    @Test
    fun `it does not matter in which order three devices hear of each other`() {
        val totals = listOf(0, 1, 2).flatMap { x -> listOf(0, 1, 2).map { y -> x to y } }.filter { (x, y) -> x != y }
            .map { (first, last) ->
                var result = emptyList<String>()
                group(3) { devices ->
                    devices[0].add("Mantra", LocalTime(20, 0), type = "COUNT", offset = 10)
                    meet(*devices.toTypedArray())
                    devices[0].malas(2)
                    devices[1].answer(3)
                    devices[1].rename("Renamed")
                    devices[2].setDay(4)
                    devices[2].mantras(110)
                    val states = devices.map { it.read() }
                    val middle = 3 - first - last
                    for (device in devices) for (from in listOf(first, middle, last)) device.receive(states[from])
                    for (device in devices) assertEquals(devices[0].dump(), device.dump(), "$first, $last")
                    assertEquals(10 + 2 + 3 + 4 + 1, devices[0].total())
                    result = devices[0].dump()
                }
                result
            }
        assertEquals(1, totals.toSet().size)
    }

    @Test
    fun `a device that joins later or again brings only what is new`() = group(4) { devices ->
        val (a, b, c) = devices
        val again = devices.last()
        a.add("Mantra", LocalTime(20, 0), type = "COUNT", offset = 10)
        meet(a, b, c)
        a.mantras(110)
        b.mantras(60)
        c.malas(3)
        c.mantras(7)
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
        assertEquals(listOf(2, 60 + 2, 7 + 5), listOf(a, b, again).map { it.loose() })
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
            listOf(PracticePreset.TAWA, PracticePreset.AVALOKITESHVARA).forEach { device.graph.presetCreator.create(it) }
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
            assertEquals(4, device.total())
            assertEquals(30, device.loose())
        }
    }

    @Test
    fun `an answer whose reminder time was deleted elsewhere is kept once`() = group(3) { (a, b, c) ->
        a.add("Mantra", LocalTime(8, 0), type = "COUNT")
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
    fun `mantras taken back from the same malas on three devices are missing once each`() = group(3) { (a, b, c) ->
        a.add("Mantra", type = "COUNT")
        a.malas(3)
        meet(a, b, c)
        a.mantras(-1)
        b.mantras(-110)
        c.mantras(-2)
        meet(a, b)
        meet(b, c)
        meet(a, b, c)
        val devices = listOf(a, b, c)
        for (device in devices) assertEquals(a.total(), device.total())
        assertEquals(3 * 108 - 113, a.total() * 108 + devices.sumOf { it.loose() })
    }

    @Test
    fun `whatever the devices do, they agree and no mantra is lost or doubled`() {
        for (seed in 1..25) {
            group(2 + seed % 4) { devices ->
                val random = Random(seed)
                devices[0].add("Mantra", LocalTime(20, 0), type = "COUNT", offset = 1_000)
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
                }
                assertEquals(mantras, devices[0].total() * 108 + devices.sumOf { it.loose() }, "seed $seed")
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
            a.add("Mantra", LocalTime(8, 0), type = "COUNT")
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
        phone.add("Mantra", LocalTime(8, 0), type = "COUNT")
        meet(phone, pc)
        phone.answer(2)
        phone.malas(1)
        phone.mantras(110)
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
                assertTrue(item.at % 1.days.inWholeMilliseconds < 100_000, "a time in $item")
                item.entry?.let { assertTrue(midnight.matches(it.answeredAt), "a time in $item") }
            }
        }
    }

    @Test
    fun `the note of a sitting reaches the others, changes and goes with the later edit`() = group(3) { (a, b, c) ->
        a.add("Shiné", LocalTime(8, 0))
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
        phone.add("Mantra", LocalTime(8, 0), type = "COUNT")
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
            PracticePreset.entries.forEach { app.graph.presetCreator.create(it) }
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

    @Test
    fun `devices that shared their single mantras go on with the same malas`() = pair { phone, pc ->
        phone.add("Mantra", type = "COUNT", offset = 10)
        meet(phone, pc)
        phone.malas(4)
        pc.malas(1)
        meet(phone, pc)
        // Of the four malas of the phone two were filled by both, and 14 mantras are loose.
        for (device in listOf(phone, pc)) {
            device.haveFormerCounts(mapOf("device0" to 150, "device1" to 100, "copied by device1" to -20), filled = 2)
        }
        val before = listOf(phone, pc).map { it.dump() }
        assertEquals(phone.read(), pc.read())
        val kinds = phone.graph.database.syncDao().findItems().map { it.kind }.toSet()
        assertEquals(setOf("PRACTICE", "OFFSET", "ORIGIN", "DAY"), kinds)
        assertEquals(2, phone.read().values.count { it.key.kind == SyncKind.ORIGIN })
        repeat(2) { meet(phone, pc) }
        assertEquals(before, listOf(phone, pc).map { it.dump() })
        assertEquals(listOf(15, 15), listOf(phone, pc).map { it.total() })
        assertEquals(listOf(14, 14), listOf(phone, pc).map { it.loose() })
        pc.mantras(-15)
        meet(phone, pc)
        assertEquals(listOf(14, 14), listOf(phone, pc).map { it.total() })
    }

    @Test
    fun `mantras taken back below nothing before stay taken off the total`() = pair { phone, pc ->
        phone.add("Mantra", type = "COUNT", offset = 10)
        meet(phone, pc)
        for (device in listOf(phone, pc)) device.haveFormerCounts(mapOf("device0" to -3, "device1" to -2), filled = 0)
        val known = phone.read()
        pc.pass()
        // Nobody changed the starting total now: that would win over a change made on another device.
        assertEquals(known, pc.read())
        repeat(2) { meet(phone, pc) }
        assertEquals(listOf(9, 9), listOf(phone, pc).map { it.total() })
        assertEquals(listOf(103, 103), listOf(phone, pc).map { it.loose() })
    }
}

private fun ReminderOccurrenceEntity.isToday() =
    scheduledDate == TODAY.toString()
