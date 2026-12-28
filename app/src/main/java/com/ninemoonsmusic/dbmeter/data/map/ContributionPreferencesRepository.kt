package com.ninemoonsmusic.dbmeter.data.map

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ninemoonsmusic.dbmeter.domain.map.ContributionPreferencesState
import com.ninemoonsmusic.dbmeter.domain.map.ContributionPreferencesStore
import com.ninemoonsmusic.dbmeter.domain.map.ContributorIdentityPolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

val Context.worldMapDataStore: DataStore<Preferences> by preferencesDataStore(name = "world_noise_map_prefs")

/**
 * Opt-in DataStore backing anonymous World Noise Map contribution settings.
 * Contribution is strictly OFF by default until the user explicitly consents.
 */
class ContributionPreferencesRepository(
    private val context: Context
) : ContributionPreferencesStore {

    private object Keys {
        val CONTRIBUTION_ENABLED = booleanPreferencesKey("contribution_enabled")
        val CONSENT_PROMPTED = booleanPreferencesKey("consent_prompted")
        val CONTRIBUTOR_SALT = stringPreferencesKey("contributor_salt")
    }

    override val stateFlow: Flow<ContributionPreferencesState> = context.worldMapDataStore.data
        .catch { err ->
            if (err is IOException) emit(emptyPreferences()) else throw err
        }
        .map { prefs ->
            ContributionPreferencesState(
                contributionEnabled = prefs[Keys.CONTRIBUTION_ENABLED] ?: false,
                consentPrompted = prefs[Keys.CONSENT_PROMPTED] ?: false,
                contributorSalt = prefs[Keys.CONTRIBUTOR_SALT] ?: ""
            )
        }

    override suspend fun setContributionEnabled(enabled: Boolean) {
        context.worldMapDataStore.edit { prefs ->
            prefs[Keys.CONTRIBUTION_ENABLED] = enabled
            prefs[Keys.CONSENT_PROMPTED] = true
            if (enabled && prefs[Keys.CONTRIBUTOR_SALT].isNullOrBlank()) {
                prefs[Keys.CONTRIBUTOR_SALT] = ContributorIdentityPolicy.generateSalt()
            }
        }
    }

    override suspend fun markConsentPrompted() {
        context.worldMapDataStore.edit { prefs ->
            prefs[Keys.CONSENT_PROMPTED] = true
        }
    }

    override suspend fun ensureContributorSalt(): String {
        val current = stateFlow.first().contributorSalt
        if (current.length == 64) return current
        var created = ""
        context.worldMapDataStore.edit { prefs ->
            val existing = prefs[Keys.CONTRIBUTOR_SALT]
            if (!existing.isNullOrBlank() && existing.length == 64) {
                created = existing
            } else {
                created = ContributorIdentityPolicy.generateSalt()
                prefs[Keys.CONTRIBUTOR_SALT] = created
            }
        }
        return created
    }
}
