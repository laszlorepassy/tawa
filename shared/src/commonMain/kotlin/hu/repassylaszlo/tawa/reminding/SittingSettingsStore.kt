package hu.repassylaszlo.tawa.reminding

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import hu.repassylaszlo.tawa.portability.SettingKeys
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Off until asked for: it needs a system permission the app otherwise never mentions. */
const val DEFAULT_DO_NOT_DISTURB_ENABLED = false

/**
 * How a sitting is signalled, what it begins and ends with, and whether it turns Do Not Disturb on ([SittingDnd]), in
 * the app's shared store. Of this device only: it is not synced, but is in the backups.
 */
@Suppress("TooManyFunctions") // One for each setting.
class SittingSettingsStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val doNotDisturb: Flow<Boolean> =
        dataStore.data.map { prefs -> prefs[DO_NOT_DISTURB_KEY] ?: DEFAULT_DO_NOT_DISTURB_ENABLED }

    val signal: Flow<SittingSignal> = dataStore.data.map { it.signal() }

    val sounds: Flow<Map<SittingMoment, GongSound>> =
        dataStore.data.map { prefs -> SittingMoment.entries.associateWith { prefs.sound(it) } }

    val intervalGong: Flow<IntervalGong> = dataStore.data.map { it.intervalGong() }

    val texts: Flow<Map<SittingText, SittingTextChoice>> =
        dataStore.data.map { prefs -> SittingText.entries.associateWith { prefs.text(it) } }

    /** All of the above that a [SittingSet] keeps. */
    val setup: Flow<SittingSetup> = dataStore.data.map { it.setup() }

    /** The saved ones, oldest first. */
    val sets: Flow<List<SittingSet>> = dataStore.data.map { sittingSets(it[SETS_KEY]) }

    /** Replaces the one of the same name, in its place. */
    suspend fun saveSet(set: SittingSet) = editSets { sets ->
        if (sets.any { it.name == set.name }) sets.map { if (it.name == set.name) set else it } else sets + set
    }

    suspend fun deleteSet(name: String) = editSets { sets -> sets.filterNot { it.name == name } }

    private suspend fun editSets(change: (List<SittingSet>) -> List<SittingSet>) {
        dataStore.edit { it[SETS_KEY] = change(sittingSets(it[SETS_KEY])).toText() }
    }

    /** The owner's wording of a text that [setup] does not show is kept. */
    suspend fun use(setup: SittingSetup) {
        dataStore.edit { prefs ->
            prefs[SIGNAL_KEY] = setup.signal.name
            prefs[PC_SOUND_KEY] = setup.isHeardOnPc
            prefs[soundKey(SittingMoment.START)] = setup.startSound.name
            prefs[soundKey(SittingMoment.END)] = setup.endSound.name
            prefs[INTERVAL_GONG_KEY] = setup.intervalGong.name
            for ((text, choice) in setup.texts()) {
                prefs[shownKey(text)] = choice.isShown
                val own = choice.own
                if (choice.isShown) if (own == null) prefs.remove(ownKey(text)) else prefs[ownKey(text)] = own
            }
        }
    }

    suspend fun setTextShown(text: SittingText, shown: Boolean) {
        dataStore.edit { it[shownKey(text)] = shown }
    }

    /** `null` goes back to the traditional wording. */
    suspend fun setOwnText(text: SittingText, own: String?) {
        dataStore.edit { if (own == null) it.remove(ownKey(text)) else it[ownKey(text)] = own }
    }

    suspend fun currentDoNotDisturb(): Boolean = doNotDisturb.first()

    suspend fun setDoNotDisturb(enabled: Boolean) {
        dataStore.edit { it[DO_NOT_DISTURB_KEY] = enabled }
    }

    suspend fun currentCue(moment: SittingMoment) = SittingCue(signal.first(), sounds.first().getValue(moment))

    suspend fun setSignal(signal: SittingSignal) {
        dataStore.edit { it[SIGNAL_KEY] = signal.name }
    }

    suspend fun setSound(moment: SittingMoment, sound: GongSound) {
        dataStore.edit { it[soundKey(moment)] = sound.name }
    }

    suspend fun setIntervalGong(interval: IntervalGong) {
        dataStore.edit { it[INTERVAL_GONG_KEY] = interval.name }
    }

    companion object {
        private val DO_NOT_DISTURB_KEY = booleanPreferencesKey("sitting_do_not_disturb")
        private val SIGNAL_KEY = stringPreferencesKey("sitting_signal")
        private val INTERVAL_GONG_KEY = stringPreferencesKey("sitting_interval_gong")
        private val SETS_KEY = stringPreferencesKey("sitting_sets")

        /** Only the PC has it as a setting. */
        val PC_SOUND_KEY = booleanPreferencesKey("windows_sitting_gong")

        /** For the backups. */
        val KEYS = SettingKeys(
            switches = SittingText.entries.map(::shownKey),
            texts = SittingMoment.entries.map(::soundKey) + SittingText.entries.map(::ownKey) +
                INTERVAL_GONG_KEY + SETS_KEY,
        )

        /** Those that only the phone has. */
        val PHONE_KEYS = SettingKeys(switches = listOf(DO_NOT_DISTURB_KEY), texts = listOf(SIGNAL_KEY))

        private fun soundKey(moment: SittingMoment) = stringPreferencesKey("sitting_sound_${moment.name.lowercase()}")
        private fun shownKey(text: SittingText) = booleanPreferencesKey("sitting_text_${text.name.lowercase()}")
        private fun ownKey(text: SittingText) = stringPreferencesKey("sitting_text_${text.name.lowercase()}_own")

        private fun Preferences.signal() =
            SittingSignal.entries.firstOrNull { it.name == this[SIGNAL_KEY] } ?: SittingSignal.CHIME

        private fun Preferences.sound(moment: SittingMoment) =
            GongSound.entries.firstOrNull { it.name == this[soundKey(moment)] } ?: GongSound.SMALL_BOWL

        private fun Preferences.intervalGong() =
            IntervalGong.entries.firstOrNull { it.name == this[INTERVAL_GONG_KEY] } ?: IntervalGong.OFF

        private fun Preferences.text(text: SittingText) =
            SittingTextChoice(this[shownKey(text)] ?: false, this[ownKey(text)])

        private fun Preferences.setup() = SittingSetup(
            signal = signal(),
            isHeardOnPc = this[PC_SOUND_KEY] ?: true,
            startSound = sound(SittingMoment.START),
            endSound = sound(SittingMoment.END),
            intervalGong = intervalGong(),
            opening = text(SittingText.OPENING).ifShown(),
            dedication = text(SittingText.DEDICATION).ifShown(),
        )

        /** The wording of a text that is not shown does not count. */
        private fun SittingTextChoice.ifShown() = takeIf { it.isShown } ?: SittingTextChoice()

        private fun SittingSetup.texts() =
            mapOf(SittingText.OPENING to opening, SittingText.DEDICATION to dedication)
    }
}
