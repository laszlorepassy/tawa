package hu.repassylaszlo.tawa.sync

import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlinx.coroutines.test.runTest

private const val CODE = "tawa-sync:1:AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8"
private const val ROOM = "cae091f6adb04f9c7f5dd19cd952666111e8d38967788c1aff1b4d2cded60075"
private const val FINGERPRINT = "b1707b3568c29422120f8f9dd6d067404ae86fe8fef2af0de298e8ee00d37624"

/** [MESSAGE], as the apps released in December 2026 encrypted it. */
private const val SEALED =
    "9k9vZm6c94N/0r9XVnZ9441CDNT1LD1sf79E2Joz5bpLW1wvLPTXPyM7GdOOewEWu0nuZHDUFoHaWAIM/yOT4Clxk6B6FbkjA8RX2d/J7/YV" +
        "FJQRpNEkScWcIpuDnReP9Ewth2UFb31eFPbdcgon4eGVWuYIOoNgsUWlwck+hWcZ9+6F2Alv62qPJJzSPwdqtlLYrX40vythn2JNjcjVa8" +
        "Cmp7WhZoKxRPYL3QHDZKLwGqh/iEEUkdj6S0ocycuxfKp1o1yv6U90CBVlnYEOMEzfZIjDbARdfjVr6fg0jOfOfQ2Pq/5EqGqkGaONVXfS" +
        "u5twgA+D79h7u4sVSd9eJkLk5+RDCmyKrKsYNrfzWVOYVp0cQO9ssUKTqS5FvuROTF9y0bcoFGifrB/YY4CB8MUQz+eqCLbGpZ57M2Ocb6" +
        "XO7pT3NFFmtYCdfXRQIVX3y6wcLgLlsXbgthkxXLWm1G5VO0vfE4TYqSFA7fopWXDeNzY3sGvpuiGR/aRsOgHHmwBea8o="

private val MESSAGE = SyncMessage.State(
    // That of the released apps, not the current one.
    3,
    listOf(
        SyncItem(
            practiceKey("p1"),
            1_780_000_000_000,
            PracticeContent(
                "Ülő meditáció", -16_711_936, createdAt = "2026-05-28T20:26:40Z", timerMinutes = 20,
                practiceType = "TIMED", dailyGoal = 2,
            ),
        ),
        SyncItem(
            answerKey("p1", "2026-05-29", "s1"),
            1_780_050_000_000,
            EntryContent(
                "2026-05-29", "COMPLETED", answeredAt = "2026-05-29T10:20:00Z", source = "IN_APP", minutes = 20,
                note = "Csendes „reggel”",
            ),
        ),
        SyncItem(dayKey("p2", "2026-05-29", "d1"), 2, AmountContent(3)),
    ),
)

/** What the released apps made has to stay readable, and the devices have to meet in the same room. */
class SyncSampleTest {
    private val secret = assertNotNull(SyncSecret.parse(CODE))

    @Test
    fun codeAndRoomAreThoseOfTheReleasedApps() = runTest {
        assertEquals(CODE, secret.code)
        assertEquals(ROOM, secret.room())
    }

    @Test
    fun aMessageOfAReleasedAppCanBeRead() = runTest {
        assertEquals<SyncMessage>(MESSAGE, secret.openMessage(Base64.decode(SEALED)))
    }

    @Test
    fun aNewMessageCanBeReadBack() = runTest {
        assertEquals<SyncMessage>(MESSAGE, secret.openMessage(secret.seal(MESSAGE)))
    }

    @Test
    fun theFingerprintIsThatOfTheReleasedApps() = runTest {
        assertEquals(FINGERPRINT, MESSAGE.toState().fingerprint())
    }
}
