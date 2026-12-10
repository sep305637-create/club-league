package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.BackgroundStyle
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.ThemePalette
import com.example.ui.theme.ThemePreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "fcm_prefs")

internal const val MAX_ACCOUNTS_PER_PHONE = 10

internal fun normalizePhoneAccountKey(emailOrUid: String): String =
  emailOrUid.trim().lowercase()

internal fun isPhoneAccountLimitReached(
  existingKeys: Set<String>,
  candidateKey: String,
  maxAccounts: Int = MAX_ACCOUNTS_PER_PHONE,
): Boolean {
  val norm = normalizePhoneAccountKey(candidateKey)
  if (norm.isBlank()) return false
  val normalizedSet = existingKeys.map { normalizePhoneAccountKey(it) }.filter { it.isNotBlank() }.toSet()
  if (norm in normalizedSet) return false
  return normalizedSet.size >= maxAccounts
}

class SessionStore(private val context: Context) {
  companion object {
    private const val CURRENT_WORLD_SEED_VERSION = "v7_dual_currency_12attrs_freeagents"
    private val KEY_ACTIVE_USER_ID = stringPreferencesKey("active_user_id")
    private val KEY_DEVICE_ID = stringPreferencesKey("device_id")
    private val KEY_BACKEND_JWT = stringPreferencesKey("backend_jwt")
    private val KEY_WORLD_SEED_VERSION = stringPreferencesKey("world_seed_version")
    private val KEY_CREATED_ACCOUNT_EMAILS = stringSetPreferencesKey("device_created_account_emails")
    private val KEY_GLOBAL_THEME_MODE = stringPreferencesKey("theme_mode")
    private val KEY_GLOBAL_THEME_PALETTE = stringPreferencesKey("theme_palette")
    private val KEY_GLOBAL_THEME_BACKGROUND = stringPreferencesKey("theme_background")

    private fun userModeKey(userId: String) = stringPreferencesKey("theme_mode_$userId")
    private fun userPaletteKey(userId: String) = stringPreferencesKey("theme_palette_$userId")
    private fun userBackgroundKey(userId: String) = stringPreferencesKey("theme_background_$userId")
  }

  @Volatile
  private var cachedDeviceId: String? = null

  val activeUserIdFlow: Flow<String?> = context.dataStore.data.map { prefs -> prefs[KEY_ACTIVE_USER_ID] }

  fun themePreferencesFlow(userId: String?): Flow<ThemePreferences> =
    context.dataStore.data.map { prefs ->
      val modeKey =
        if (!userId.isNullOrBlank()) prefs[userModeKey(userId)] ?: prefs[KEY_GLOBAL_THEME_MODE]
        else prefs[KEY_GLOBAL_THEME_MODE]
      val paletteKey =
        if (!userId.isNullOrBlank()) prefs[userPaletteKey(userId)] ?: prefs[KEY_GLOBAL_THEME_PALETTE]
        else prefs[KEY_GLOBAL_THEME_PALETTE]
      ThemePreferences(
        mode = ThemeMode.fromKey(modeKey),
        palette = ThemePalette.fromKey(paletteKey),
        background = BackgroundStyle.STADIUM_TURF,
      )
    }

  suspend fun getOrCreateDeviceId(): String {
    cachedDeviceId?.let { return it }
    val existing = context.dataStore.data.first()[KEY_DEVICE_ID]
    if (!existing.isNullOrBlank()) {
      cachedDeviceId = existing
      return existing
    }
    val created = "fcm_${UUID.randomUUID()}"
    cachedDeviceId = created
    context.dataStore.edit { it[KEY_DEVICE_ID] = created }
    return created
  }

  suspend fun isWorldSeeded(): Boolean =
    context.dataStore.data.first()[KEY_WORLD_SEED_VERSION] == CURRENT_WORLD_SEED_VERSION

  suspend fun markWorldSeeded() {
    context.dataStore.edit { prefs -> prefs[KEY_WORLD_SEED_VERSION] = CURRENT_WORLD_SEED_VERSION }
  }

  suspend fun saveActiveUserId(userId: String) {
    context.dataStore.edit { prefs -> prefs[KEY_ACTIVE_USER_ID] = userId }
  }

  suspend fun canCreateNewAccountOnPhone(emailOrUid: String): Boolean {
    val existing = context.dataStore.data.first()[KEY_CREATED_ACCOUNT_EMAILS].orEmpty()
    return !isPhoneAccountLimitReached(existing, emailOrUid, MAX_ACCOUNTS_PER_PHONE)
  }

  suspend fun recordCreatedAccountOnPhone(emailOrUid: String) {
    val norm = normalizePhoneAccountKey(emailOrUid)
    if (norm.isBlank()) return
    context.dataStore.edit { prefs ->
      val current = prefs[KEY_CREATED_ACCOUNT_EMAILS].orEmpty()
      if (norm !in current) {
        prefs[KEY_CREATED_ACCOUNT_EMAILS] = current + norm
      }
    }
  }

  suspend fun saveBackendJwt(jwt: String?) {
    context.dataStore.edit { prefs ->
      if (jwt.isNullOrBlank()) prefs.remove(KEY_BACKEND_JWT)
      else prefs[KEY_BACKEND_JWT] = jwt
    }
  }

  suspend fun getBackendJwt(): String? = context.dataStore.data.first()[KEY_BACKEND_JWT]

  suspend fun clearSession() {
    context.dataStore.edit { prefs ->
      prefs.remove(KEY_ACTIVE_USER_ID)
      prefs.remove(KEY_BACKEND_JWT)
    }
  }

  suspend fun saveThemeMode(userId: String?, mode: ThemeMode) {
    context.dataStore.edit { prefs ->
      prefs[KEY_GLOBAL_THEME_MODE] = mode.key
      if (!userId.isNullOrBlank()) prefs[userModeKey(userId)] = mode.key
    }
  }

  suspend fun saveThemePalette(userId: String?, palette: ThemePalette) {
    context.dataStore.edit { prefs ->
      prefs[KEY_GLOBAL_THEME_PALETTE] = palette.key
      if (!userId.isNullOrBlank()) prefs[userPaletteKey(userId)] = palette.key
    }
  }

  suspend fun saveBackgroundStyle(userId: String?, background: BackgroundStyle) {
    context.dataStore.edit { prefs ->
      prefs[KEY_GLOBAL_THEME_BACKGROUND] = BackgroundStyle.STADIUM_TURF.key
      if (!userId.isNullOrBlank()) prefs[userBackgroundKey(userId)] = BackgroundStyle.STADIUM_TURF.key
    }
  }
}
