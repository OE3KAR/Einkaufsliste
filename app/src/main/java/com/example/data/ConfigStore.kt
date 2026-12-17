package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.nextcloudDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nextcloud_settings"
)

class ConfigStore(private val context: Context) {

    private object Keys {
        val SERVER_URL = stringPreferencesKey("server_url")
        val USERNAME = stringPreferencesKey("username")
        val APP_PASSWORD = stringPreferencesKey("app_password")
        val REMOTE_FILE_PATH = stringPreferencesKey("remote_file_path")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val POLL_INTERVAL_SECONDS = intPreferencesKey("poll_interval_seconds")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
    }

    val configFlow: Flow<NextcloudConfig> = context.nextcloudDataStore.data.map { prefs ->
        NextcloudConfig(
            serverUrl = prefs[Keys.SERVER_URL] ?: "",
            username = prefs[Keys.USERNAME] ?: "",
            appPassword = prefs[Keys.APP_PASSWORD] ?: "",
            remoteFilePath = prefs[Keys.REMOTE_FILE_PATH] ?: NextcloudConfig.DEFAULT_REMOTE_PATH,
            displayName = prefs[Keys.DISPLAY_NAME] ?: "",
            pollIntervalSeconds = prefs[Keys.POLL_INTERVAL_SECONDS]
                ?: NextcloudConfig.DEFAULT_POLL_INTERVAL_SECONDS,
            appLanguage = AppLanguage.fromTag(prefs[Keys.APP_LANGUAGE]),
        )
    }

    suspend fun saveConfig(config: NextcloudConfig) {
        context.nextcloudDataStore.edit { prefs ->
            prefs[Keys.SERVER_URL] = config.normalizedServerUrl
            prefs[Keys.USERNAME] = config.username.trim()
            prefs[Keys.APP_PASSWORD] = config.appPassword
            prefs[Keys.REMOTE_FILE_PATH] = config.normalizedRemotePath
            prefs[Keys.DISPLAY_NAME] = config.displayName.trim()
            prefs[Keys.POLL_INTERVAL_SECONDS] = config.pollIntervalSeconds.coerceIn(2, 60)
            prefs[Keys.APP_LANGUAGE] = config.appLanguage.tag
        }
    }

    suspend fun saveLanguage(language: AppLanguage) {
        context.nextcloudDataStore.edit { prefs ->
            prefs[Keys.APP_LANGUAGE] = language.tag
        }
    }

    suspend fun clearCredentials() {
        context.nextcloudDataStore.edit { prefs ->
            prefs.remove(Keys.APP_PASSWORD)
            prefs.remove(Keys.USERNAME)
        }
    }
}
