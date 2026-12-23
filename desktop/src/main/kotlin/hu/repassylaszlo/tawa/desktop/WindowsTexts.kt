package hu.repassylaszlo.tawa.desktop

import androidx.compose.runtime.Composable
import hu.repassylaszlo.tawa.core.ui.AppLanguage
import hu.repassylaszlo.tawa.core.ui.platform.isLinux
import hu.repassylaszlo.tawa.core.ui.text.Str
import hu.repassylaszlo.tawa.core.ui.text.TextSource
import hu.repassylaszlo.tawa.core.ui.text.Texts
import hu.repassylaszlo.tawa.core.ui.text.XmlTexts
import hu.repassylaszlo.tawa.core.ui.text.currentTexts
import java.util.Locale

private const val HUNGARIAN = "hu"

/** The shared texts, but for those that speak of a phone, and the ones only the desktop app has. */
class WindowsTexts private constructor(
    private val shared: XmlTexts,
    private val replaced: Map<Str, String>,
    val own: OwnTexts,
) : Texts by shared {
    override fun get(text: Str, vararg args: Any): String = replaced[text] ?: shared.get(text, *args)

    companion object {
        val ENGLISH = WindowsTexts(
            XmlTexts.ENGLISH,
            mapOf(Str.markdown_export_share to "Copy"),
            if (isLinux) ENGLISH_LINUX_TEXTS else ENGLISH_TEXTS,
        )
        val HUNGARIAN = WindowsTexts(
            XmlTexts.HUNGARIAN,
            mapOf(Str.markdown_export_share to "Másolás"),
            if (isLinux) HUNGARIAN_LINUX_TEXTS else HUNGARIAN_TEXTS,
        )
    }
}

data class OwnTexts(
    val open: String,
    val quit: String,
    val quitSupporting: String,
    val pause: String,
    val pauseSupporting: String,
    val pausedTooltip: String,
    val close: String,
    val theme: String,
    val themeSystem: String,
    val themeLight: String,
    val themeDark: String,
    val windowsSection: String,
    val autostart: String,
    val autostartSupporting: String,
    val reminderGong: String,
    val reminderGongSupporting: String,
    val sittingGong: String,
    val sittingGongSupporting: String,
)

private val ENGLISH_TEXTS = OwnTexts(
    open = "Open Tawa",
    quit = "Quit",
    quitSupporting = "Closing the window leaves Tawa running, for the reminders. Start it again to open the window.",
    pause = "Pause reminders",
    pauseSupporting = "Nothing pops up until you turn this off. The times stay open on the Reminders screen.",
    pausedTooltip = "Tawa – reminders paused",
    close = "Later",
    theme = "Appearance",
    themeSystem = "Same as Windows",
    themeLight = "Light",
    themeDark = "Dark",
    windowsSection = "Windows",
    autostart = "Start with Windows",
    autostartSupporting = "Tawa waits next to the clock, so that reminders can reach you.",
    reminderGong = "Chime with reminders",
    reminderGongSupporting = "Off, they appear without a sound.",
    sittingGong = "Chime at the start and the end",
    sittingGongSupporting = "Off, a sitting begins and ends without a sound.",
)

private val ENGLISH_LINUX_TEXTS = ENGLISH_TEXTS.copy(
    themeSystem = "Same as the system",
    windowsSection = "Linux",
    autostart = "Start at login",
    autostartSupporting = "Tawa waits without a window, so that reminders can reach you.",
)

private val HUNGARIAN_TEXTS = OwnTexts(
    open = "Tawa megnyitása",
    quit = "Kilépés",
    quitSupporting = "Az ablak bezárása után a Tawa tovább fut az emlékeztetőkért. Az ablak újraindítással nyílik meg.",
    pause = "Emlékeztetők szüneteltetése",
    pauseSupporting = "Amíg be van kapcsolva, semmi nem ugrik fel. Az időpontok" +
        " az Emlékeztetők képernyőn nyitva maradnak.",
    pausedTooltip = "Tawa – az emlékeztetők szünetelnek",
    close = "Később",
    theme = "Megjelenés",
    themeSystem = "Mint a Windowsé",
    themeLight = "Világos",
    themeDark = "Sötét",
    windowsSection = "Windows",
    autostart = "Indítás a Windowszal",
    autostartSupporting = "A Tawa az óra mellett várakozik, hogy az emlékeztetők elérjenek.",
    reminderGong = "Hang az emlékeztetőkhöz",
    reminderGongSupporting = "Kikapcsolva hang nélkül jelennek meg.",
    sittingGong = "Hang az ülés elején és végén",
    sittingGongSupporting = "Kikapcsolva az ülés hang nélkül kezdődik és ér véget.",
)

private val HUNGARIAN_LINUX_TEXTS = HUNGARIAN_TEXTS.copy(
    themeSystem = "Mint a rendszeré",
    windowsSection = "Linux",
    autostart = "Indítás bejelentkezéskor",
    autostartSupporting = "A Tawa ablak nélkül várakozik, hogy az emlékeztetők elérjenek.",
)

/** The texts in the language chosen in [settings]. */
class DesktopTextSource(private val settings: DesktopSettings) : TextSource {
    // Read at the start: DesktopWindows changes the default for the date and time fields.
    private val systemLanguage = Locale.getDefault(Locale.Category.DISPLAY).language

    override fun current(): WindowsTexts = of(settings.choices.value.language)

    override fun everyLanguage(): List<Texts> = listOf(WindowsTexts.ENGLISH, WindowsTexts.HUNGARIAN)

    fun of(language: AppLanguage): WindowsTexts =
        if ((language.tag ?: systemLanguage) == HUNGARIAN) WindowsTexts.HUNGARIAN else WindowsTexts.ENGLISH
}

@Composable
fun ownTexts(): OwnTexts = (currentTexts() as? WindowsTexts ?: WindowsTexts.ENGLISH).own
