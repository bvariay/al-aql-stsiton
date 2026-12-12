package com.alaqel.station.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "alaqel_station_prefs")

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class AppLanguage(val code: String, val isRtl: Boolean) {
    ARABIC("ar", true),
    ENGLISH("en", false)
}
enum class PortalMode { STAFF, CUSTOMER }

data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.ARABIC,
    val activeStaffId: Long = 1L,
    val portalMode: PortalMode = PortalMode.STAFF,
    val customerMeterNumber: String = "AQ-10001",
    val savedPrinterName: String = "",
    val savedPrinterAddress: String = ""
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val ACTIVE_STAFF_ID = longPreferencesKey("active_staff_id")
        val PORTAL_MODE = stringPreferencesKey("portal_mode")
        val CUSTOMER_METER = stringPreferencesKey("customer_meter")
        val PRINTER_NAME = stringPreferencesKey("printer_name")
        val PRINTER_ADDRESS = stringPreferencesKey("printer_address")
        val ONBOARDED = booleanPreferencesKey("onboarded")
    }

    val preferences: Flow<AppPreferences> = context.dataStore.data.map { prefs ->
        AppPreferences(
            themeMode = runCatching { ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: "SYSTEM") }.getOrDefault(ThemeMode.SYSTEM),
            language = if (prefs[Keys.LANGUAGE] == "en") AppLanguage.ENGLISH else AppLanguage.ARABIC,
            activeStaffId = prefs[Keys.ACTIVE_STAFF_ID] ?: 1L,
            portalMode = runCatching { PortalMode.valueOf(prefs[Keys.PORTAL_MODE] ?: "STAFF") }.getOrDefault(PortalMode.STAFF),
            customerMeterNumber = prefs[Keys.CUSTOMER_METER] ?: "AQ-10001",
            savedPrinterName = prefs[Keys.PRINTER_NAME] ?: "",
            savedPrinterAddress = prefs[Keys.PRINTER_ADDRESS] ?: ""
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setActiveStaffId(staffId: Long) {
        context.dataStore.edit { it[Keys.ACTIVE_STAFF_ID] = staffId }
    }

    suspend fun setPortalMode(mode: PortalMode, customerMeter: String? = null) {
        context.dataStore.edit {
            it[Keys.PORTAL_MODE] = mode.name
            if (!customerMeter.isNullOrBlank()) {
                it[Keys.CUSTOMER_METER] = customerMeter.trim().uppercase()
            }
        }
    }

    suspend fun savePrinter(name: String, address: String) {
        context.dataStore.edit {
            it[Keys.PRINTER_NAME] = name
            it[Keys.PRINTER_ADDRESS] = address
        }
    }
}
