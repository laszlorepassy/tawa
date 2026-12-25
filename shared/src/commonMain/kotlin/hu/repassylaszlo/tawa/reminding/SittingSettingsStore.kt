package hu.repassylaszlo.tawa.reminding

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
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
class SittingSettingsStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val doNotDisturb: Flow<Boolean> =
        dataStore.data.map { prefs -> prefs[DO_NOT_DISTURB_KEY] ?: DEFAULT_DO_NOT_DISTURB_ENABLED }

    val signal: Flow<SittingSignal> = dataStore.data.map { prefs ->
        SittingSignal.entries.firstOrNull { it.name == prefs[SIGNAL_KEY] } ?: SittingSignal.CHIME
    }

    val sounds: Flow<Map<SittingMoment, GongSound>> = dataStore.data.map { prefs ->
        SittingMoment.entries.associateWith { moment ->
            GongSound.entries.firstOrNull { it.name == prefs[soundKey(moment)] } ?: GongSound.SMALL_BOWL
        }
    }

    /** One of [PREPARATION_SECONDS]. */
    val preparationSeconds: Flow<Int> =
        dataStore.data.map { prefs -> prefs[PREPARATION_KEY]?.takeIf { it in PREPARATION_SECONDS } ?: 0 }

    val intervalGong: Flow<IntervalGong> = dataStore.data.map { prefs ->
        IntervalGong.entries.firstOrNull { it.name == prefs[INTERVAL_GONG_KEY] } ?: IntervalGong.OFF
    }

    val texts: Flow<Map<SittingText, SittingTextChoice>> = dataStore.data.map { prefs ->
        SittingText.entries.associateWith { SittingTextChoice(prefs[shownKey(it)] ?: false, prefs[ownKey(it)]) }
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

    suspend fun setPreparationSeconds(seconds: Int) {
        dataStore.edit { it[PREPARATION_KEY] = seconds }
    }

    suspend fun setIntervalGong(interval: IntervalGong) {
        dataStore.edit { it[INTERVAL_GONG_KEY] = interval.name }
    }

    companion object {
        private val DO_NOT_DISTURB_KEY = booleanPreferencesKey("sitting_do_not_disturb")
        private val SIGNAL_KEY = stringPreferencesKey("sitting_signal")
        private val PREPARATION_KEY = intPreferencesKey("sitting_preparation_seconds")
        private val INTERVAL_GONG_KEY = stringPreferencesKey("sitting_interval_gong")

        /** For the backups. */
        val KEYS = SettingKeys(
            switches = SittingText.entries.map(::shownKey),
            numbers = listOf(PREPARATION_KEY),
            texts = SittingMoment.entries.map(::soundKey) + SittingText.entries.map(::ownKey) + INTERVAL_GONG_KEY,
        )

        /** Those that only the phone has. */
        val PHONE_KEYS = SettingKeys(switches = listOf(DO_NOT_DISTURB_KEY), texts = listOf(SIGNAL_KEY))

        private fun soundKey(moment: SittingMoment) = stringPreferencesKey("sitting_sound_${moment.name.lowercase()}")
        private fun shownKey(text: SittingText) = booleanPreferencesKey("sitting_text_${text.name.lowercase()}")
        private fun ownKey(text: SittingText) = stringPreferencesKey("sitting_text_${text.name.lowercase()}_own")
    }
}
