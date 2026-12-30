package hu.repassylaszlo.tawa.reminding

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import hu.repassylaszlo.tawa.portability.SettingKeys
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Off until asked for: it needs a system permission the app otherwise never mentions. */
const val DEFAULT_DO_NOT_DISTURB_ENABLED = false

/**
 * How a sitting is signalled, what it begins and ends with, and whether it turns Do Not Disturb on ([SittingDnd]), in
 * the app's shared store: in general, and for the practices that were set up on the timer. Of this device only: it is
 * not synced, but is in the backups. Only the [prayers] are synced too.
 */
class SittingSettingsStore(
    private val dataStore: DataStore<Preferences>,
) {
    val doNotDisturb: Flow<Boolean> =
        dataStore.data.map { prefs -> prefs[DO_NOT_DISTURB_KEY] ?: DEFAULT_DO_NOT_DISTURB_ENABLED }

    /** The general setup, and those of the single practices. */
    val setups: Flow<SittingSetups> =
        dataStore.data.map { SittingSetups(it.general(), practiceSetups(it[PRACTICE_SETUPS_KEY])) }

    /** The owner's wording of the texts; the traditional one is not in it. The same for every practice. */
    val wordings: Flow<Map<SittingText, String>> = dataStore.data.map { prefs ->
        SittingText.entries.mapNotNull { text -> prefs[wordingKey(text)]?.let { text to it } }.toMap()
    }

    val prayers: Flow<Prayers> = dataStore.data.map { it.prayers() }.distinctUntilChanged()

    /** Makes the prayers those of [after], as another device has them. */
    suspend fun setPrayers(after: Prayers) {
        dataStore.edit { prefs ->
            val before = prefs.prayers()
            if (before == after) return@edit
            val own = practiceSetups(prefs[PRACTICE_SETUPS_KEY]).toMutableMap()
            (before.shown.keys + after.shown.keys).forEach { place ->
                val (scope, text) = place
                val isShown = after.shown[place]
                if (isShown == before.shown[place]) return@forEach
                if (scope != GENERAL_SCOPE) {
                    own[scope] = (own[scope] ?: SetupChoices()).with(text, isShown)
                } else if (isShown == null) {
                    prefs.remove(shownKey(text))
                } else {
                    prefs[shownKey(text)] = isShown
                }
            }
            if (own.isNotEmpty()) prefs[PRACTICE_SETUPS_KEY] = own.toText()
            SittingText.entries.forEach { text ->
                val wording = after.wordings[text]
                if (wording == null) prefs.remove(wordingKey(text)) else prefs[wordingKey(text)] = wording
            }
        }
    }

    /** Changes the setup kept at [key], or with `null` the general one, by what is in [choices]. */
    suspend fun change(key: String?, choices: SetupChoices) {
        dataStore.edit { prefs ->
            if (key == null) {
                prefs.putGeneral(choices)
            } else {
                val own = practiceSetups(prefs[PRACTICE_SETUPS_KEY])
                prefs[PRACTICE_SETUPS_KEY] = (own + (key to (own[key] ?: SetupChoices()) + choices)).toText()
            }
        }
    }

    /** Forgets the lengths at [keys], which the practices themselves have by now. */
    suspend fun forgetLengths(keys: Set<String>) {
        dataStore.edit { prefs ->
            val own = practiceSetups(prefs[PRACTICE_SETUPS_KEY])
            prefs[PRACTICE_SETUPS_KEY] = own.mapValues { (key, choices) ->
                if (key in keys) choices.copy(minutes = null, practiceMinutes = null) else choices
            }.toText()
        }
    }

    /** What is kept at [from] goes to [to], where what is there already is kept. */
    suspend fun move(from: String, to: String) {
        dataStore.edit { prefs ->
            val own = practiceSetups(prefs[PRACTICE_SETUPS_KEY])
            val moved = own[from] ?: return@edit
            prefs[PRACTICE_SETUPS_KEY] = (own - from + (to to (own[to] ?: moved))).toText()
        }
    }

    /** That of [sitting], or the general one for a sitting that has none, as those begun by an earlier version. */
    suspend fun setupOf(sitting: Sitting?): SittingSetup = sitting?.setup ?: setups.first().general

    /** `null` goes back to the traditional wording. */
    suspend fun setWording(text: SittingText, own: String?) {
        dataStore.edit { if (own == null) it.remove(wordingKey(text)) else it[wordingKey(text)] = own }
    }

    suspend fun currentDoNotDisturb(): Boolean = doNotDisturb.first()

    suspend fun setDoNotDisturb(enabled: Boolean) {
        dataStore.edit { it[DO_NOT_DISTURB_KEY] = enabled }
    }

    companion object {
        private val DO_NOT_DISTURB_KEY = booleanPreferencesKey("sitting_do_not_disturb")
        private val SIGNAL_KEY = stringPreferencesKey("sitting_signal")
        private val INTERVAL_GONG_KEY = stringPreferencesKey("sitting_interval_gong")
        private val PRACTICE_SETUPS_KEY = stringPreferencesKey("sitting_practice_setups")

        /** Only the PC has it as a setting, and in its backups. */
        val PC_SOUND_KEY = booleanPreferencesKey("windows_sitting_gong")

        /** For the backups. */
        val KEYS = SettingKeys(
            switches = SittingText.entries.map(::shownKey),
            texts = SittingMoment.entries.map(::soundKey) + SittingText.entries.map(::wordingKey) +
                INTERVAL_GONG_KEY + PRACTICE_SETUPS_KEY,
        )

        /** Those that only the phone has. */
        val PHONE_KEYS = SettingKeys(switches = listOf(DO_NOT_DISTURB_KEY), texts = listOf(SIGNAL_KEY))

        private fun soundKey(moment: SittingMoment) = stringPreferencesKey("sitting_sound_${moment.name.lowercase()}")
        private fun shownKey(text: SittingText) = booleanPreferencesKey("sitting_text_${text.name.lowercase()}")
        private fun wordingKey(text: SittingText) =
            stringPreferencesKey("sitting_text_${text.name.lowercase()}_own")

        private fun Preferences.sound(moment: SittingMoment) =
            GongSound.entries.firstOrNull { it.name == this[soundKey(moment)] } ?: GongSound.SMALL_BOWL

        private fun Preferences.prayers(): Prayers {
            val general = SittingText.entries.mapNotNull { text ->
                this[shownKey(text)]?.let { (GENERAL_SCOPE to text) to it }
            }
            val own = practiceSetups(this[PRACTICE_SETUPS_KEY]).flatMap { (scope, choices) ->
                SittingText.entries.mapNotNull { text -> choices.shows(text)?.let { (scope to text) to it } }
            }
            val wordings = SittingText.entries.mapNotNull { text -> this[wordingKey(text)]?.let { text to it } }
            return Prayers((general + own).toMap(), wordings.toMap())
        }

        private fun Preferences.general() = SittingSetup(
            signal = SittingSignal.entries.firstOrNull { it.name == this[SIGNAL_KEY] } ?: SittingSignal.CHIME,
            isHeardOnPc = this[PC_SOUND_KEY] ?: true,
            startSound = sound(SittingMoment.START),
            endSound = sound(SittingMoment.END),
            intervalGong = IntervalGong.entries.firstOrNull { it.name == this[INTERVAL_GONG_KEY] } ?: IntervalGong.OFF,
            opening = this[shownKey(SittingText.OPENING)] ?: false,
            dedication = this[shownKey(SittingText.DEDICATION)] ?: false,
        )

        private fun MutablePreferences.putGeneral(choices: SetupChoices) {
            choices.signal?.let { this[SIGNAL_KEY] = it.name }
            choices.isHeardOnPc?.let { this[PC_SOUND_KEY] = it }
            choices.startSound?.let { this[soundKey(SittingMoment.START)] = it.name }
            choices.endSound?.let { this[soundKey(SittingMoment.END)] = it.name }
            choices.intervalGong?.let { this[INTERVAL_GONG_KEY] = it.name }
            choices.opening?.let { this[shownKey(SittingText.OPENING)] = it }
            choices.dedication?.let { this[shownKey(SittingText.DEDICATION)] = it }
        }
    }
}
