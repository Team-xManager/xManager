package com.xc3fff0e.xmanager.data.settings

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** How the app picks its colours. AMOLED is dark with true-black surfaces. */
enum class ThemeMode { SYSTEM, LIGHT, DARK, AMOLED }

/** How a list of builds is ordered. Mirrors xManager's sort options. */
enum class SortOrder { NEWEST, OLDEST, NAME, SIZE }

/** How the downloader is allowed to use the network. */
enum class DownloadNetwork { WIFI_ONLY, ANY }

/** How a downloaded build is handed to the phone. */
enum class InstallMode {
    BUILT_IN,
    EXTERNAL,

    /** Ask which installer each time a build is installed. */
    ASK,
}

/**
 * Accent colours offered in Settings. EMERALD is the brand default and the
 * only one that may pair with Android's dynamic colour.
 */
enum class Accent { EMERALD, BLUE, VIOLET, PINK, ORANGE, AMBER, RED, CYAN }

/**
 * Everything the user can change in Settings, kept in one SharedPreferences
 * file and exposed as flows so the UI and the theme follow instantly.
 *
 * The item list and wording follow xManager's Settings screen.
 */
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

    /** Banner strip above the tab bar. */
    private val _bannerAds = MutableStateFlow(readAdFormat(KEY_ADS_BANNER))
    val bannerAds: StateFlow<Boolean> = _bannerAds.asStateFlow()

    /** Interstitial on tab changes and the app-open ad when coming back. */
    private val _interstitialAds = MutableStateFlow(readAdFormat(KEY_ADS_INTERSTITIAL))
    val interstitialAds: StateFlow<Boolean> = _interstitialAds.asStateFlow()

    /** Rewarded video before a download. */
    private val _rewardedAds = MutableStateFlow(readAdFormat(KEY_ADS_REWARDED))
    val rewardedAds: StateFlow<Boolean> = _rewardedAds.asStateFlow()

    /**
     * One per-format ad switch. The old master "Support ads" switch lived in
     * [KEY_ADS]; a user who had that off must not start seeing ads again now
     * that the master switch is gone, so an off master forces all three off.
     */
    private fun readAdFormat(key: String): Boolean {
        val masterOff = prefs.contains(KEY_ADS) && !prefs.getBoolean(KEY_ADS, true)
        return !masterOff && prefs.getBoolean(key, true)
    }

    /**
     * The rewarded ad unit the catalogue supplied, as xManager 5.9 did with its
     * `Rewarded_Ads` field. Blank means "use the built-in unit".
     */
    private val _adUnitId = MutableStateFlow(prefs.getString(KEY_AD_UNIT, null).orEmpty())
    val adUnitId: StateFlow<String> = _adUnitId.asStateFlow()

    /** Last time a release check succeeded, kept so the Updates card survives a restart. */
    private val _lastCheckedAt = MutableStateFlow(prefs.getLong(KEY_LAST_CHECKED, 0L))
    val lastCheckedAt: StateFlow<Long> = _lastCheckedAt.asStateFlow()

    /** The newest release tag we last saw on GitHub. */
    private val _lastSeenRelease = MutableStateFlow(prefs.getString(KEY_LAST_SEEN, null).orEmpty())
    val lastSeenRelease: StateFlow<String> = _lastSeenRelease.asStateFlow()

    /** The newest release tag the user was actually told about. */
    private val _lastNotifiedRelease = MutableStateFlow(prefs.getString(KEY_LAST_NOTIFIED, null).orEmpty())
    val lastNotifiedRelease: StateFlow<String> = _lastNotifiedRelease.asStateFlow()

    /**
     * The version that was installed when the dialog was dismissed. The dialog
     * is silenced per release *per installed build*: a marker written by an
     * older build must not hide the news after the app itself was updated.
     */
    private val _lastNotifiedInstalled = MutableStateFlow(prefs.getString(KEY_LAST_NOTIFIED_FOR, null).orEmpty())
    val lastNotifiedInstalled: StateFlow<String> = _lastNotifiedInstalled.asStateFlow()

    /** Whether the launch-time update check is allowed to run. */
    private val _launchCheck = MutableStateFlow(prefs.getBoolean(KEY_LAUNCH_CHECK, true))
    val launchCheck: StateFlow<Boolean> = _launchCheck.asStateFlow()

    /** Built-in session installer, or a third-party installer app. */
    private val _installMode = MutableStateFlow(readInstallMode())
    val installMode: StateFlow<InstallMode> = _installMode.asStateFlow()

    /** Package name of the chosen installer app; blank when none is picked. */
    private val _installerPackage =
        MutableStateFlow(prefs.getString(KEY_INSTALLER_PACKAGE, null).orEmpty())
    val installerPackage: StateFlow<String> = _installerPackage.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit { putString(KEY_THEME, mode.name) }
        _themeMode.value = mode
    }

    fun setDynamicColor(enabled: Boolean) {
        // Dynamic colour only applies to the default Emerald accent; picking
        // another accent turns it off so the two never fight.
        val next = enabled && _accent.value == Accent.EMERALD
        prefs.edit { putBoolean(KEY_DYNAMIC, next) }
        _dynamicColor.value = next
    }

    /** Choosing a non-default accent switches dynamic colour off. */
    fun setAccent(accent: Accent) {
        prefs.edit {
            putString(KEY_ACCENT, accent.name)
            if (accent != Accent.EMERALD) putBoolean(KEY_DYNAMIC, false)
        }
        _accent.value = accent
        if (accent != Accent.EMERALD) _dynamicColor.value = false
    }

    /** Also drives the downloader: Wi-Fi only vs allow mobile data. */
    fun setWifiOnly(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_WIFI_ONLY, enabled) }
        _wifiOnly.value = enabled
    }

    /**
     * Stores the language tag. Only a short, well-formed BCP-47 tag is kept —
     * letters, digits and dashes, at most 20 characters — so a hand-edited or
     * restored backup cannot hand [java.util.Locale.forLanguageTag] a value it
     * has to guess at.
     */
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

    fun setUpdateNotifications(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_UPDATE_NOTIFY, enabled) }
        _updateNotifications.value = enabled
    }

    /**
     * Picking EXTERNAL without a chosen app cannot stick, so the mode stays
     * built-in until an app is actually picked. ASK needs no app, because the
     * user chooses one per install.
     */
    fun setInstallMode(mode: InstallMode) {
        val next = if (mode == InstallMode.EXTERNAL && _installerPackage.value.isBlank()) {
            InstallMode.BUILT_IN
        } else {
            mode
        }
        prefs.edit { putString(KEY_INSTALL_MODE, next.name) }
        _installMode.value = next
    }

    /**
     * Turns "ask which installer every time" on or off. Turning it off goes back
     * to whichever fixed choice was there before, without forgetting the app.
     */
    fun setAskInstaller(enabled: Boolean) {
        val next = when {
            enabled -> InstallMode.ASK
            _installerPackage.value.isNotBlank() -> InstallMode.EXTERNAL
            else -> InstallMode.BUILT_IN
        }
        prefs.edit { putString(KEY_INSTALL_MODE, next.name) }
        _installMode.value = next
    }

    /** Choosing an installer app also switches the mode over to it. */
    fun setInstallerPackage(packageName: String) {
        val clean = packageName.trim()
        val toBuiltIn = clean.isBlank() && _installMode.value == InstallMode.EXTERNAL
        prefs.edit {
            putString(KEY_INSTALLER_PACKAGE, clean)
            if (clean.isNotBlank()) putString(KEY_INSTALL_MODE, InstallMode.EXTERNAL.name)
            if (toBuiltIn) putString(KEY_INSTALL_MODE, InstallMode.BUILT_IN.name)
        }
        _installerPackage.value = clean
        if (clean.isNotBlank()) {
            _installMode.value = InstallMode.EXTERNAL
        } else if (toBuiltIn) {
            _installMode.value = InstallMode.BUILT_IN
        }
    }

    /** Switches back to the built-in installer, keeping the picked app. */
    fun useBuiltInInstaller() {
        prefs.edit { putString(KEY_INSTALL_MODE, InstallMode.BUILT_IN.name) }
        _installMode.value = InstallMode.BUILT_IN
    }

    /** Off means no rewarded video before a download. */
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

    /** Remembers what the catalogue said about the rewarded ad unit. */
    fun setAdUnitId(id: String?) {
        val clean = id?.trim().orEmpty()
        prefs.edit { putString(KEY_AD_UNIT, clean) }
        _adUnitId.value = clean
    }

    fun setLaunchCheck(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_LAUNCH_CHECK, enabled) }
        _launchCheck.value = enabled
    }

    /** Records a successful release check so the Updates card is not blank after a restart. */
    fun recordReleaseCheck(tag: String, atMillis: Long = System.currentTimeMillis()) {
        prefs.edit {
            putLong(KEY_LAST_CHECKED, atMillis)
            putString(KEY_LAST_SEEN, tag)
        }
        _lastCheckedAt.value = atMillis
        _lastSeenRelease.value = tag
    }

    /** Records the release tag the user has now been shown, so the dialog stays dismissed. */
    fun recordNotifiedRelease(tag: String, installed: String = "") {
        prefs.edit {
            putString(KEY_LAST_NOTIFIED, tag)
            putString(KEY_LAST_NOTIFIED_FOR, installed)
        }
        _lastNotifiedRelease.value = tag
        _lastNotifiedInstalled.value = installed
    }

    /**
     * One JSON blob for the backup export, keyed by preference name.
     *
     * Custom catalogue URLs are deliberately left out: a backup file can be
     * copied, shared or synced, and the user's own source links must not leak
     * that way. Everything else round-trips.
     */
    fun exportAll(): Map<String, Any?> = mapOf(
        KEY_THEME to _themeMode.value.name,
        KEY_DYNAMIC to _dynamicColor.value,
        KEY_ACCENT to _accent.value.name,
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

    /** Applies a previously exported blob; unknown keys are ignored. */
    fun importAll(values: Map<String, Any?>) {
        // Theme and accent first: setAccent switches dynamic colour off, so
        // applying the imported dynamic flag before it would lose the value.
        values[KEY_THEME]?.toString()?.let { stored ->
            ThemeMode.entries.firstOrNull { it.name == stored }?.let(::setThemeMode)
        }
        values[KEY_ACCENT]?.toString()?.let { stored ->
            Accent.entries.firstOrNull { it.name == stored }?.let(::setAccent)
        }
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

    /**
     * A stored EXTERNAL choice with no app behind it falls back to built-in, so
     * a cleared or restored backup can never leave installs pointing at nothing.
     */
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

    private fun readSort(key: String, fallback: SortOrder = SortOrder.NEWEST): SortOrder {
        val stored = prefs.getString(key, null)
        return SortOrder.entries.firstOrNull { it.name == stored } ?: fallback
    }

    companion object {
        /** `en`, `pt-rBR`, `zh-rTW`, `gu` and the like. */
        private val LANGUAGE_TAG = Regex("^[A-Za-z]{2,8}([-_][A-Za-z0-9]{2,8})*$")

        private const val PREFS = "xmanager_settings"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_DYNAMIC = "dynamic_color"
        private const val KEY_ACCENT = "accent"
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
