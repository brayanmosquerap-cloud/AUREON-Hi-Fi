package com.example.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppearancePreferences
import com.example.model.EqualizerPreset
import com.example.model.InterfaceModePreference
import com.example.model.LibraryCategory
import com.example.model.SortCriteria
import com.example.model.SortDirection
import com.example.model.TopNavigationPreferences
import com.example.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.aureonDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aureon_hifi_prefs"
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val AMOLED_MODE = booleanPreferencesKey("amoled_mode")
        val DYNAMIC_COLORS = booleanPreferencesKey("dynamic_colors")
        val MANUAL_ACCENT_ARGB = intPreferencesKey("manual_accent_argb")
        val LAST_CUSTOM_ACCENT_ARGB = intPreferencesKey("last_custom_accent_argb")
        val TOP_NAV_HIDDEN_CATEGORY_IDS = stringSetPreferencesKey("top_nav_hidden_category_ids")
        val INTERFACE_MODE = stringPreferencesKey("interface_mode_preference")

        val SORT_CRITERIA = stringPreferencesKey("sort_criteria")
        val SORT_DIRECTION = stringPreferencesKey("sort_direction")

        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val EQ_CUSTOM_LEVELS = stringPreferencesKey("eq_custom_levels")
        val GAPLESS_ENABLED = booleanPreferencesKey("gapless_enabled")
        val AUTO_PLAY_ON_ALBUM_SELECT = booleanPreferencesKey("auto_play_on_album_select")
    }

    /**
     * Obsolete keys from previously exposed visual, gesture, and side-drawer settings.
     * Legacy sidebar visibility is migrated to TOP_NAV_HIDDEN_CATEGORY_IDS before removal.
     */
    private object ObsoleteKeys {
        val LEGACY_SIDEBAR_HIDDEN_SECTION_IDS = stringSetPreferencesKey("sidebar_hidden_section_ids")

        val ALL: List<Preferences.Key<*>> = listOf(
            floatPreferencesKey("ambient_glow_intensity"),
            floatPreferencesKey("cover_size_scale"),
            floatPreferencesKey("collapsed_spine_width_dp"),
            floatPreferencesKey("carousel_density"),
            floatPreferencesKey("text_scale"),
            floatPreferencesKey("drag_sensitivity"),
            floatPreferencesKey("inertia_intensity"),
            floatPreferencesKey("animation_speed"),
            booleanPreferencesKey("haptic_feedback"),
            booleanPreferencesKey("pinch_zoom"),
            booleanPreferencesKey("reduce_motion"),
            LEGACY_SIDEBAR_HIDDEN_SECTION_IDS,
        )
    }

    private fun readTopNavigationPreferences(prefs: Preferences): TopNavigationPreferences {
        val currentHidden = prefs[Keys.TOP_NAV_HIDDEN_CATEGORY_IDS]
        if (currentHidden != null) {
            return TopNavigationPreferences(
                hiddenCategoryIds = TopNavigationPreferences.sanitizeHiddenIds(currentHidden)
            )
        }
        val legacyHidden = prefs[ObsoleteKeys.LEGACY_SIDEBAR_HIDDEN_SECTION_IDS]
        if (legacyHidden != null) {
            return TopNavigationPreferences(
                hiddenCategoryIds = TopNavigationPreferences.migrateFromLegacySidebarHiddenIds(legacyHidden)
            )
        }
        return TopNavigationPreferences.Default
    }

    private fun readAppearance(prefs: Preferences): AppearancePreferences {
        val manualAccent = (prefs[Keys.MANUAL_ACCENT_ARGB] ?: AppearancePreferences.DEFAULT_MANUAL_ACCENT_ARGB) or
            0xFF000000.toInt()
        val lastCustom = (prefs[Keys.LAST_CUSTOM_ACCENT_ARGB] ?: manualAccent) or 0xFF000000.toInt()
        val interfaceMode = prefs[Keys.INTERFACE_MODE]
            ?.let { runCatching { InterfaceModePreference.valueOf(it) }.getOrNull() }
            ?: InterfaceModePreference.AUTO
        return AppearancePreferences(
            amoledMode = prefs[Keys.AMOLED_MODE] ?: true,
            dynamicColorsEnabled = prefs[Keys.DYNAMIC_COLORS] ?: true,
            manualAccentArgb = manualAccent,
            lastCustomAccentArgb = lastCustom,
            topNavigationPreferences = readTopNavigationPreferences(prefs),
            interfaceMode = interfaceMode,
        )
    }

    private fun readUserPreferences(prefs: Preferences): UserPreferences {
        return UserPreferences(
            appearance = readAppearance(prefs),
            sortCriteria = prefs[Keys.SORT_CRITERIA]
                ?.let { runCatching { SortCriteria.valueOf(it) }.getOrNull() }
                ?: SortCriteria.YEAR,
            sortDirection = prefs[Keys.SORT_DIRECTION]
                ?.let { runCatching { SortDirection.valueOf(it) }.getOrNull() }
                ?: SortDirection.ASCENDING,
            equalizerEnabled = prefs[Keys.EQ_ENABLED] ?: false,
            equalizerPreset = prefs[Keys.EQ_PRESET]
                ?.let { runCatching { EqualizerPreset.valueOf(it) }.getOrNull() }
                ?: EqualizerPreset.FLAT,
            customEqLevelsMb = prefs[Keys.EQ_CUSTOM_LEVELS]
                ?.split(",")
                ?.mapNotNull { it.trim().toShortOrNull() }
                ?: emptyList(),
            gaplessEnabled = prefs[Keys.GAPLESS_ENABLED] ?: true,
            autoPlayOnAlbumSelect = prefs[Keys.AUTO_PLAY_ON_ALBUM_SELECT] ?: true,
        )
    }

    val preferencesFlow: Flow<UserPreferences> = context.aureonDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { readUserPreferences(it) }
        .distinctUntilChanged()

    val appearancePreferencesFlow: Flow<AppearancePreferences> = context.aureonDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { readAppearance(it) }
        .distinctUntilChanged()

    val topNavigationPreferencesFlow: Flow<TopNavigationPreferences> = appearancePreferencesFlow
        .map { it.topNavigationPreferences }
        .distinctUntilChanged()

    /**
     * Migrates any legacy sidebar visibility preferences into TOP_NAV_HIDDEN_CATEGORY_IDS,
     * then removes obsolete visual, gesture, and sidebar keys without touching other preferences.
     */
    suspend fun cleanupObsoletePreferences() {
        context.aureonDataStore.edit { prefs ->
            val legacySidebarHidden = prefs[ObsoleteKeys.LEGACY_SIDEBAR_HIDDEN_SECTION_IDS]
            if (legacySidebarHidden != null && !prefs.contains(Keys.TOP_NAV_HIDDEN_CATEGORY_IDS)) {
                prefs[Keys.TOP_NAV_HIDDEN_CATEGORY_IDS] =
                    TopNavigationPreferences.migrateFromLegacySidebarHiddenIds(legacySidebarHidden)
            }
            ObsoleteKeys.ALL.forEach { key ->
                if (prefs.contains(key)) {
                    prefs.remove(key)
                }
            }
        }
    }

    suspend fun updatePreferences(transform: (UserPreferences) -> UserPreferences) {
        context.aureonDataStore.edit { prefs ->
            val current = readUserPreferences(prefs)
            val next = transform(current)
            prefs[Keys.AMOLED_MODE] = next.appearance.amoledMode
            prefs[Keys.DYNAMIC_COLORS] = next.appearance.dynamicColorsEnabled
            prefs[Keys.MANUAL_ACCENT_ARGB] = next.appearance.manualAccentArgb or 0xFF000000.toInt()
            prefs[Keys.LAST_CUSTOM_ACCENT_ARGB] = next.appearance.lastCustomAccentArgb or 0xFF000000.toInt()
            prefs[Keys.TOP_NAV_HIDDEN_CATEGORY_IDS] = TopNavigationPreferences.sanitizeHiddenIds(
                next.appearance.topNavigationPreferences.hiddenCategoryIds
            )
            prefs[Keys.INTERFACE_MODE] = next.appearance.interfaceMode.name
            prefs[Keys.SORT_CRITERIA] = next.sortCriteria.name
            prefs[Keys.SORT_DIRECTION] = next.sortDirection.name
            prefs[Keys.EQ_ENABLED] = next.equalizerEnabled
            prefs[Keys.EQ_PRESET] = next.equalizerPreset.name
            prefs[Keys.EQ_CUSTOM_LEVELS] = next.customEqLevelsMb.joinToString(",")
            prefs[Keys.GAPLESS_ENABLED] = next.gaplessEnabled
            prefs[Keys.AUTO_PLAY_ON_ALBUM_SELECT] = next.autoPlayOnAlbumSelect
        }
    }

    suspend fun setAmoledMode(enabled: Boolean) {
        context.aureonDataStore.edit { prefs ->
            prefs[Keys.AMOLED_MODE] = enabled
        }
    }

    suspend fun setDynamicColorsEnabled(enabled: Boolean) {
        context.aureonDataStore.edit { prefs ->
            prefs[Keys.DYNAMIC_COLORS] = enabled
        }
    }

    suspend fun setManualAccentColor(argb: Int, isCustom: Boolean) {
        val opaque = argb or 0xFF000000.toInt()
        context.aureonDataStore.edit { prefs ->
            prefs[Keys.MANUAL_ACCENT_ARGB] = opaque
            if (isCustom) {
                prefs[Keys.LAST_CUSTOM_ACCENT_ARGB] = opaque
            }
        }
    }

    suspend fun setInterfaceMode(mode: InterfaceModePreference) {
        context.aureonDataStore.edit { prefs ->
            prefs[Keys.INTERFACE_MODE] = mode.name
        }
    }

    suspend fun setTopNavCategoryVisible(category: LibraryCategory, visible: Boolean) {
        if (category.isAlwaysVisible) return
        context.aureonDataStore.edit { prefs ->
            val current = readTopNavigationPreferences(prefs)
            val updated = current.withVisibility(category, visible)
            prefs[Keys.TOP_NAV_HIDDEN_CATEGORY_IDS] = updated.hiddenCategoryIds
            prefs.remove(ObsoleteKeys.LEGACY_SIDEBAR_HIDDEN_SECTION_IDS)
        }
    }

    suspend fun resetTopNavDefaults() {
        context.aureonDataStore.edit { prefs ->
            prefs[Keys.TOP_NAV_HIDDEN_CATEGORY_IDS] = emptySet()
            prefs.remove(ObsoleteKeys.LEGACY_SIDEBAR_HIDDEN_SECTION_IDS)
        }
    }

    suspend fun resetAllDefaults() {
        context.aureonDataStore.edit { it.clear() }
    }
}
