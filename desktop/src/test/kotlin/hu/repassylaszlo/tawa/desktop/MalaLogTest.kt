package hu.repassylaszlo.tawa.desktop

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runDesktopComposeUiTest
import hu.repassylaszlo.tawa.core.ui.platform.BackHandlers
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.domain.at
import hu.repassylaszlo.tawa.domain.minusDays
import hu.repassylaszlo.tawa.domain.plusDays
import hu.repassylaszlo.tawa.tracking.InAppEntryStatus
import hu.repassylaszlo.tawa.tracking.MALA_RECORDS_KEPT
import hu.repassylaszlo.tawa.tracking.MalaRecord
import hu.repassylaszlo.tawa.tracking.shownOn
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import org.junit.Test

/** The times at which malas were recorded, which this device alone keeps. */
@OptIn(ExperimentalTestApi::class)
class MalaLogTest : SyncDevices() {
    private suspend fun Device.log() = graph.malaLog.records.first()

    private suspend fun Device.noted() = log().map { it.malas to it.isFromSync }

    private fun one(block: suspend (Device) -> Unit) = group(1) { (device) -> block(device) }

    @Test
    fun `every way of recording malas is noted with its time, and so is what is taken away`() = one { device ->
        device.add("Tara", LocalTime(8, 0), type = "COUNT")
        val practice = device.practices().single().id
        repeat(2) { device.malas(1) }
        assertEquals(2, device.log().map { it.atEpochMs }.toSet().size)
        device.setDay(5, TODAY.minusDays(1))
        device.setDay(4, TODAY.minusDays(1))
        device.answer(3)
        val slot = device.graph.repository.findSlotsFor(practice).single().id
        device.graph.entryWriter.clearAnswer(practice, TODAY, slot)
        // The same number again changes nothing, and neither does a no.
        device.setDay(2)
        device.graph.entryWriter.answerInApp(practice, TODAY, slot, InAppEntryStatus.MISSED)
        assertEquals(listOf(1, 1, 5, -1, 3, -3), device.log().map { it.malas })
        assertEquals(listOf(2, 3).map { "${TODAY.minusDays(1)}" }, device.log().slice(2..3).map { it.date })
    }

    @Test
    fun `the counter notes only the full mala`() = one { device ->
        device.add("Tara", type = "COUNT")
        device.mantras(109)
        assertEquals(listOf(1), device.log().map { it.malas })
        device.mantras(-2)
        assertEquals(listOf(1, -1), device.log().map { it.malas })
    }

    @Test
    fun `the last ones of each practice are kept, and none of a deleted one`() = one { device ->
        device.add("Tara", type = "COUNT")
        repeat(MALA_RECORDS_KEPT + 3) { device.malas(it + 1) }
        assertEquals((4..MALA_RECORDS_KEPT + 3).toList(), device.log().map { it.malas })
        device.graph.repository.delete(device.practices().single().id)
        device.add("Mani", type = "COUNT")
        device.malas(1)
        assertEquals(listOf(1), device.log().map { it.malas })
    }

    @Test
    fun `what another device brings is noted once, as it arrives`() = pair { one, other ->
        one.add("Tara", type = "COUNT")
        one.malas(2, TODAY.minusDays(1))
        one.malas(1)
        meet(one, other)
        assertEquals(listOf(3 to true), other.noted())
        assertEquals(null, other.log().single().date)
        assertEquals(listOf(2 to false, 1 to false), one.noted())

        other.malas(4)
        meet(one, other)
        assertEquals(listOf(2 to false, 1 to false, 4 to true), one.noted())
        assertEquals("$TODAY", one.log().last().date)
        one.setDay(4)
        meet(one, other)
        meet(one, other)
        assertEquals(listOf(3 to true, 4 to false, -1 to true), other.noted())
    }

    @Test
    fun `a backup has none of it, and reading one back leaves none to see`() = one { device ->
        device.add("Tara", type = "COUNT")
        device.malas(2)
        val backup = device.export()
        assertFalse("mala_log" in backup || "atEpochMs" in backup)
        device.import(backup)
        val practice = device.practices().single().id
        assertEquals(emptyList(), device.log().filter { it.practiceId == practice })
        device.malas(1)
        assertEquals(listOf(1), device.log().map { it.malas })
    }

    @Test
    fun `the page shows those of today, or else the last few`() {
        fun at(time: String) = LocalDateTime.parse(time).toInstant(TimeZone.UTC).toEpochMilliseconds()
        fun record(time: String, malas: Int, day: String = time.take(10)) = MalaRecord(1, at(time), day, malas)
        val timeOf = { ms: Long -> Instant.fromEpochMilliseconds(ms).at(TimeZone.UTC) }
        val earlier = (1..5).map { record("2026-12-2${it - 1}T10:00", it) }
        val shown = earlier.shownOn(TODAY.plusDays(5), timeOf)
        assertEquals(listOf(5, 4, 3), shown.map { it.malas })
        assertEquals(TODAY.plusDays(1), shown.first().recordedOn)

        val today = (earlier + record("${TODAY}T11:00", -1, day = "${TODAY.minusDays(1)}")).shownOn(TODAY, timeOf)
        assertEquals(listOf(-1, 4), today.map { it.malas })
        assertEquals(listOf(TODAY.minusDays(1), null), today.map { it.day })
    }

    @Test
    fun `they are at the bottom of the page of the practice`() =
        runDesktopComposeUiTest(width = 1100, height = 1000) {
            show(TestApp(folder.root, now = LocalTime(7, 5))) { app ->
                val practice = runBlocking { app.addPractice("Tara", type = "COUNT", goal = 3) }
                val state = DesktopState(app.reminders, app.scope, inTray = false)
                setContent { Themed { WindowContent(app.graph, app.parts, state, BackHandlers(), app.viewModels) } }
                finishOnboarding()
                openPractice("Tara")
                assert(isGone(texts.get(Str.mala_records)))
                click(texts.get(Str.mantras_add_one))
                // Closed until the title is pressed.
                click(texts.get(Str.mala_records))
                await("07:05")
                runBlocking {
                    app.time.time = LocalTime(14, 32)
                    app.graph.counter.setDay(practice, TODAY.minusDays(1), 4)
                    app.graph.counter.setDay(practice, TODAY.minusDays(1), 3)
                    app.time.time = LocalTime(20, 10)
                    app.graph.counter.add(practice, TODAY, 1)
                }
                await("−1 málá, december 22. napjához")
                onNodeWithText("20:10").performScrollTo()
                picture("mala-records")
                repeat(3) { runBlocking { app.graph.counter.add(practice, TODAY, 1) } }
                click(texts.get(Str.mala_records_all, 7))
                await("07:05")
            }
        }
}
