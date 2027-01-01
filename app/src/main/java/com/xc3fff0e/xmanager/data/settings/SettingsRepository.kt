package com.xc3fff0e.xmanager.data.settings

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK, AMOLED }

enum class SortOrder { NEWEST, OLDEST, NAME, SIZE }

enum class DownloadNetwork { WIFI_ONLY, ANY }

enum class InstallMode {
    BUILT_IN,
    EXTERNAL,

    ASK,

    AUTO,
}

enum class Accent { EMERALD, BLUE, VIOLET, PINK, ORANGE, CUSTOM }

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(readThemeMode())
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _dynamicColor = MutableStateFlow(prefs.getBoolean(KEY_DYNAMIC, false))
    val dynamicColor: StateFlow<Boolean> = _dynamicColor.asStateFlow()

    private val _accent = MutableStateFlow(readAccent())
    val accent: StateFlow<Accent> = _accent.asStateFlow()

    private val _customColor = MutableStateFlow(readCustomColor())
    val customColor: StateFlow<Int> = _customColor.asStateFlow()

    private val _wifiOnly = MutableStateFlow(prefs.getBoolean(KEY_WIFI_ONLY, false))
    val wifiOnly: StateFlow<Boolean> = _wifiOnly.asStateFlow()

    private val _language = MutableStateFlow(prefs.getString(KEY_LANGUAGE, "system") ?: "system")
    val language: StateFlow<String> = _language.asStateFlow()

    private val _homeSort = MutableStateFlow(readSort(KEY_HOME_SORT))
    val homeSort: StateFlow<SortOrder> = _homeSort.asStateFlow()

    private val _versionSort = MutableStateFlow(readSort(KEY_VERSION_SORT, SortOrder.NEWEST))
    val versionSort: StateFlow<SortOrder> = _versionSort.asStateFlow()

    private val _downloadSort = MutableStateFlow(readSort(KEY_DOWNLOAD_SORT))
    val downloadSort: StateFlow<SortOrder> = _downloadSort.asStateFlow()

    private val _updateNotifications = MutableStateFlow(prefs.getBoolean(KEY_UPDATE_NOTIFY, true))
    val updateNotifications: StateFlow<Boolean> = _updateNotifications.asStateFlow()

    private val _bannerAds = MutableStateFlow(readAdFormat(KEY_ADS_BANNER))
    val bannerAds: StateFlow<Boolean> = _bannerAds.asStateFlow()

    private val _interstitialAds = MutableStateFlow(readAdFormat(KEY_ADS_INTERSTITIAL))
    val interstitialAds: StateFlow<Boolean> = _interstitialAds.asStateFlow()

    private val _rewardedAds = MutableStateFlow(readAdFormat(KEY_ADS_REWARDED))
    val rewardedAds: StateFlow<Boolean> = _rewardedAds.asStateFlow()

    private fun readAdFormat(key: String): Boolean {
        val masterOff = prefs.contains(KEY_ADS) && !prefs.getBoolean(KEY_ADS, true)
        return !masterOff && prefs.getBoolean(key, true)
    }

    private val _adUnitId = MutableStateFlow(prefs.getString(KEY_AD_UNIT, null).orEmpty())
    val adUnitId: StateFlow<String> = _adUnitId.asStateFlow()

    private val _lastCheckedAt = MutableStateFlow(prefs.getLong(KEY_LAST_CHECKED, 0L))
    val lastCheckedAt: StateFlow<Long> = _lastCheckedAt.asStateFlow()

    private val _lastSeenRelease = MutableStateFlow(prefs.getString(KEY_LAST_SEEN, null).orEmpty())
    val lastSeenRelease: StateFlow<String> = _lastSeenRelease.asStateFlow()

    private val _lastNotifiedRelease = MutableStateFlow(prefs.getString(KEY_LAST_NOTIFIED, null).orEmpty())
    val lastNotifiedRelease: StateFlow<String> = _lastNotifiedRelease.asStateFlow()

    private val _lastNotifiedInstalled = MutableStateFlow(prefs.getString(KEY_LAST_NOTIFIED_FOR, null).orEmpty())
    val lastNotifiedInstalled: StateFlow<String> = _lastNotifiedInstalled.asStateFlow()

    private val _launchCheck = MutableStateFlow(prefs.getBoolean(KEY_LAUNCH_CHECK, true))
    val launchCheck: StateFlow<Boolean> = _launchCheck.asStateFlow()

    private val _installMode = MutableStateFlow(readInstallMode())
    val installMode: StateFlow<InstallMode> = _installMode.asStateFlow()

    private val _installerPackage =
        MutableStateFlow(prefs.getString(KEY_INSTALLER_PACKAGE, null).orEmpty())
    val installerPackage: StateFlow<String> = _installerPackage.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit { putString(KEY_THEME, mode.name) }
        _themeMode.value = mode
    }

    fun setDynamicColor(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_DYNAMIC, enabled) }
        _dynamicColor.value = enabled
    }

    fun setAccent(accent: Accent) {
        prefs.edit { putString(KEY_ACCENT, accent.name) }
        _accent.value = accent
    }

    fun setCustomColor(color: Int) {
        val opaque = color or OPAQUE
        prefs.edit {
            putInt(KEY_CUSTOM_COLOR, opaque)
            putString(KEY_ACCENT, Accent.CUSTOM.name)
        }
        _customColor.value = opaque
        _accent.value = Accent.CUSTOM
    }

    fun setWifiOnly(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_WIFI_ONLY, enabled) }
        _wifiOnly.value = enabled
    }

    fun setLanguage(tag: String) {
        val clean = tag.trim()
        val safe = if (clean == "system" || LANGUAGE_TAG.matches(clean)) clean else "system"
        prefs.edit { putString(KEY_LANGUAGE, safe) }
        _language.value = safe
    }

    fun setHomeSort(order: SortOrder) {
        prefs.edit { putString(KEY_HOME_SORT, order.name) }
        _homeSort.value = order
    }

    fun setVersionSort(order: SortOrder) {
        prefs.edit { putString(KEY_VERSION_SORT, order.name) }
        _versionSort.value = order
    }

    fun setDownloadSort(order: SortOrder) {
        prefs.edit { putString(KEY_DOWNLOAD_SORT, order.name) }
        _downloadSort.value = order
    }

    fun notificationsWanted(): Boolean = prefs.getBoolean(KEY_UPDATE_NOTIFY, true)

    fun setUpdateNotifications(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_UPDATE_NOTIFY, enabled) }
        _updateNotifications.value = enabled
    }

    fun setInstallMode(mode: InstallMode) {
        val next = if (mode == InstallMode.EXTERNAL && _installerPackage.value.isBlank()) {
            InstallMode.BUILT_IN
        } else {
            mode
        }
        prefs.edit { putString(KEY_INSTALL_MODE, next.name) }
        _installMode.value = next
    }

    fun setAskInstaller(enabled: Boolean) {
        val next = if (enabled) InstallMode.ASK else manualMode()
        prefs.edit { putString(KEY_INSTALL_MODE, next.name) }
        _installMode.value = next
    }

    fun setAutoInstall(enabled: Boolean) {
        val next = if (enabled) InstallMode.AUTO else manualMode()
        prefs.edit { putString(KEY_INSTALL_MODE, next.name) }
        _installMode.value = next
    }

    fun setManualInstall() {
        val next = manualMode()
        prefs.edit { putString(KEY_INSTALL_MODE, next.name) }
        _installMode.value = next
    }

    private fun manualMode(): InstallMode =
        if (_installerPackage.value.isNotBlank()) InstallMode.EXTERNAL else InstallMode.BUILT_IN

    fun setInstallerPackage(packageName: String) {
        val clean = packageName.trim()
        val previous = _installMode.value
        val manual = previous == InstallMode.BUILT_IN || previous == InstallMode.EXTERNAL
        val next = if (manual) {
            if (clean.isNotBlank()) InstallMode.EXTERNAL else InstallMode.BUILT_IN
        } else {
            previous
        }
        prefs.edit {
            putString(KEY_INSTALLER_PACKAGE, clean)
            if (next != previous) putString(KEY_INSTALL_MODE, next.name)
        }
        _installerPackage.value = clean
        if (next != previous) _installMode.value = next
    }

    fun useBuiltInInstaller() {
        setInstallerPackage("")
    }

    fun setBannerAds(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_ADS_BANNER, enabled) }
        _bannerAds.value = enabled
    }

    fun setInterstitialAds(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_ADS_INTERSTITIAL, enabled) }
        _interstitialAds.value = enabled
    }

    fun setRewardedAds(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_ADS_REWARDED, enabled) }
        _rewardedAds.value = enabled
    }

    fun setAdUnitId(id: String?) {
        val clean = id?.trim().orEmpty()
        prefs.edit { putString(KEY_AD_UNIT, clean) }
        _adUnitId.value = clean
    }

    fun setLaunchCheck(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_LAUNCH_CHECK, enabled) }
        _launchCheck.value = enabled
    }

    fun recordReleaseCheck(tag: String, atMillis: Long = System.currentTimeMillis()) {
        prefs.edit {
            putLong(KEY_LAST_CHECKED, atMillis)
            putString(KEY_LAST_SEEN, tag)
        }
        _lastCheckedAt.value = atMillis
        _lastSeenRelease.value = tag
    }

    fun recordNotifiedRelease(tag: String, installed: String = "") {
        prefs.edit {
            putString(KEY_LAST_NOTIFIED, tag)
            putString(KEY_LAST_NOTIFIED_FOR, installed)
        }
        _lastNotifiedRelease.value = tag
        _lastNotifiedInstalled.value = installed
    }

    fun exportAll(): Map<String, Any?> = mapOf(
        KEY_THEME to _themeMode.value.name,
        KEY_DYNAMIC to _dynamicColor.value,
        KEY_ACCENT to _accent.value.name,
        KEY_CUSTOM_COLOR to _customColor.value,
        KEY_WIFI_ONLY to _wifiOnly.value,
        KEY_LANGUAGE to _language.value,
        KEY_HOME_SORT to _homeSort.value.name,
        KEY_VERSION_SORT to _versionSort.value.name,
        KEY_DOWNLOAD_SORT to _downloadSort.value.name,
        KEY_UPDATE_NOTIFY to _updateNotifications.value,
        KEY_LAUNCH_CHECK to _launchCheck.value,
        KEY_ADS_BANNER to _bannerAds.value,
        KEY_ADS_INTERSTITIAL to _interstitialAds.value,
        KEY_ADS_REWARDED to _rewardedAds.value,
    )

    fun importAll(values: Map<String, Any?>) {
        values[KEY_THEME]?.toString()?.let { stored ->
            ThemeMode.entries.firstOrNull { it.name == stored }?.let(::setThemeMode)
        }
        values[KEY_ACCENT]?.toString()?.let { stored ->
            Accent.entries.firstOrNull { it.name == stored }?.let(::setAccent)
        }
        (values[KEY_CUSTOM_COLOR] as? Number)?.toInt()?.let(::setCustomColor)
        (values[KEY_DYNAMIC] as? Boolean)?.let(::setDynamicColor)
        (values[KEY_WIFI_ONLY] as? Boolean)?.let(::setWifiOnly)
        values[KEY_LANGUAGE]?.toString()?.let(::setLanguage)
        values[KEY_HOME_SORT]?.toString()?.let { stored ->
            SortOrder.entries.firstOrNull { it.name == stored }?.let(::setHomeSort)
        }
        values[KEY_VERSION_SORT]?.toString()?.let { stored ->
            SortOrder.entries.firstOrNull { it.name == stored }?.let(::setVersionSort)
        }
        values[KEY_DOWNLOAD_SORT]?.toString()?.let { stored ->
            SortOrder.entries.firstOrNull { it.name == stored }?.let(::setDownloadSort)
        }
        (values[KEY_UPDATE_NOTIFY] as? Boolean)?.let(::setUpdateNotifications)
        (values[KEY_LAUNCH_CHECK] as? Boolean)?.let(::setLaunchCheck)
        (values[KEY_ADS_BANNER] as? Boolean)?.let(::setBannerAds)
        (values[KEY_ADS_INTERSTITIAL] as? Boolean)?.let(::setInterstitialAds)
        (values[KEY_ADS_REWARDED] as? Boolean)?.let(::setRewardedAds)
    }

    private fun readThemeMode(): ThemeMode {
        val stored = prefs.getString(KEY_THEME, null)
        return ThemeMode.entries.firstOrNull { it.name == stored } ?: ThemeMode.SYSTEM
    }

    private fun readInstallMode(): InstallMode {
        val stored = prefs.getString(KEY_INSTALL_MODE, null)
        val mode = InstallMode.entries.firstOrNull { it.name == stored } ?: InstallMode.BUILT_IN
        val pkg = prefs.getString(KEY_INSTALLER_PACKAGE, null).orEmpty()
        return if (mode == InstallMode.EXTERNAL && pkg.isBlank()) InstallMode.BUILT_IN else mode
    }

    private fun readAccent(): Accent {
        val stored = prefs.getString(KEY_ACCENT, null)
        return Accent.entries.firstOrNull { it.name == stored } ?: Accent.EMERALD
    }

    private fun readCustomColor(): Int = prefs.getInt(KEY_CUSTOM_COLOR, DEFAULT_CUSTOM) or OPAQUE

    private fun readSort(key: String, fallback: SortOrder = SortOrder.NEWEST): SortOrder {
        val stored = prefs.getString(key, null)
        return SortOrder.entries.firstOrNull { it.name == stored } ?: fallback
    }

    companion object {
        private val LANGUAGE_TAG = Regex("^[A-Za-z]{2,8}([-_][A-Za-z0-9]{2,8})*$")

        private const val PREFS = "xmanager_settings"
        private const val OPAQUE = -0x1000000
        private const val DEFAULT_CUSTOM = -7643914
        private const val KEY_THEME = "theme_mode"
        private const val KEY_DYNAMIC = "dynamic_color"
        private const val KEY_ACCENT = "accent"
        private const val KEY_CUSTOM_COLOR = "accent_custom_color"
        private const val KEY_WIFI_ONLY = "wifi_only"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_HOME_SORT = "home_sort"
        private const val KEY_VERSION_SORT = "version_sort"
        private const val KEY_DOWNLOAD_SORT = "download_sort"
        private const val KEY_UPDATE_NOTIFY = "update_notifications"
        private const val KEY_ADS = "ads_enabled"
        private const val KEY_ADS_BANNER = "ads_banner"
        private const val KEY_ADS_INTERSTITIAL = "ads_interstitial"
        private const val KEY_ADS_REWARDED = "ads_rewarded"
        private const val KEY_AD_UNIT = "ad_unit_id"
        private const val KEY_LAUNCH_CHECK = "launch_check"
        private const val KEY_INSTALL_MODE = "install_mode"
        private const val KEY_INSTALLER_PACKAGE = "installer_package"
        private const val KEY_LAST_CHECKED = "update_last_checked"
        private const val KEY_LAST_SEEN = "update_last_seen"
        private const val KEY_LAST_NOTIFIED = "update_last_notified"
        private const val KEY_LAST_NOTIFIED_FOR = "update_last_notified_for"
    }
}
