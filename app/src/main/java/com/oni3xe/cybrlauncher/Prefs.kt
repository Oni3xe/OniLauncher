package com.oni3xe.cybrlauncher

import android.content.Context
import android.content.SharedPreferences
import com.oni3xe.chromekit.theme.ButtonSize
import com.oni3xe.chromekit.theme.ButtonStyle
import com.oni3xe.cybrlauncher.chromekit.theme.ActiveTheme
import com.oni3xe.cybrlauncher.chromekit.theme.LauncherThemes
import com.oni3xe.cybrlauncher.chromekit.theme.ThemeColor
import org.json.JSONArray
import org.json.JSONObject

object Prefs {
    private const val P = "launcher_prefs"

    /**
     * Keys the home screen writes for its own state and applies on the spot (media panel open,
     * todo collapsed, keyboard height, one-time tips). Changing them doesn't need a full UI re-apply.
     */
    val HOME_STATE_KEYS = setOf(
        "media_panel_expanded", "todo_collapsed", "ime_height", "ime_height_land", "home_tip_shown", "first_launch_done",
    )

    private fun p(c: Context) = c.getSharedPreferences(P, Context.MODE_PRIVATE)

    fun registerListener(c: Context, l: SharedPreferences.OnSharedPreferenceChangeListener) =
        p(c).registerOnSharedPreferenceChangeListener(l)
    fun unregisterListener(c: Context, l: SharedPreferences.OnSharedPreferenceChangeListener) =
        p(c).unregisterOnSharedPreferenceChangeListener(l)

    // Now-playing pop-up on the home screen (collapsed by default)
    fun mediaPanelExpanded(c: Context) = p(c).getBoolean("media_panel_expanded", false)
    fun setMediaPanelExpanded(c: Context, v: Boolean) { p(c).edit().putBoolean("media_panel_expanded", v).apply() }

    fun autoDelay(c: Context) = p(c).getLong("auto_delay", 100L)
    fun setAutoDelay(c: Context, v: Long) { p(c).edit().putLong("auto_delay", v).apply() }

    fun use24hClock(c: Context) = p(c).getBoolean("use_24h", false)
    fun setUse24hClock(c: Context, v: Boolean) { p(c).edit().putBoolean("use_24h", v).apply() }

    fun isFirstLaunch(c: Context) = !p(c).getBoolean("first_launch_done", false)
    fun setFirstLaunchDone(c: Context) { p(c).edit().putBoolean("first_launch_done", true).apply() }



    // --- What's on the home screen ---
    fun showClock(c: Context) = p(c).getBoolean("show_clock", true)
    fun setShowClock(c: Context, v: Boolean) { p(c).edit().putBoolean("show_clock", v).apply() }

    fun showDate(c: Context) = p(c).getBoolean("show_date", true)
    fun setShowDate(c: Context, v: Boolean) { p(c).edit().putBoolean("show_date", v).apply() }

    // Off by default: used/total memory in the top corner, for those who like the look
    fun showRam(c: Context) = p(c).getBoolean("show_ram", false)
    fun setShowRam(c: Context, v: Boolean) { p(c).edit().putBoolean("show_ram", v).apply() }

    fun showTodo(c: Context) = p(c).getBoolean("show_todo", true)
    /** The todo collapsed to its header line by the tab on its frame. */
    fun todoCollapsed(c: Context) = p(c).getBoolean("todo_collapsed", false)
    fun setTodoCollapsed(c: Context, v: Boolean) { p(c).edit().putBoolean("todo_collapsed", v).apply() }

    /** The last keyboard inset (px from the window bottom) per orientation; 0 = not seen yet. */
    fun imeHeight(c: Context, landscape: Boolean) = p(c).getInt(if (landscape) "ime_height_land" else "ime_height", 0)
    fun setImeHeight(c: Context, landscape: Boolean, px: Int) {
        val key = if (landscape) "ime_height_land" else "ime_height"
        if (px > 0 && p(c).getInt(key, 0) != px) p(c).edit().putInt(key, px).apply()
    }
    fun setShowTodo(c: Context, v: Boolean) { p(c).edit().putBoolean("show_todo", v).apply() }

    // Labels under pinned favorites on the home screen. On by default.
    fun showFavoriteLabels(c: Context) = p(c).getBoolean("favorite_labels", true)
    fun setShowFavoriteLabels(c: Context, v: Boolean) { p(c).edit().putBoolean("favorite_labels", v).apply() }

    fun showAllAppsButton(c: Context) = p(c).getBoolean("show_all_apps_button", true)
    fun setShowAllAppsButton(c: Context, v: Boolean) { p(c).edit().putBoolean("show_all_apps_button", v).apply() }

    fun showSettingsButton(c: Context) = p(c).getBoolean("show_settings_button", true)
    fun setShowSettingsButton(c: Context, v: Boolean) { p(c).edit().putBoolean("show_settings_button", v).apply() }

    // "both", "icon", "text"
    fun navStyle(c: Context): String = p(c).getString("nav_style", "both") ?: "both"
    fun setNavStyle(c: Context, v: String) { p(c).edit().putString("nav_style", v).apply() }

    // "Open keyboard on home": off by default. The pref is only written when someone flips the
    // toggle, so users still on the old default (on) have no stored value and now read off, while
    // anyone who set it explicitly keeps their choice. That is the migration.
    fun autoKeyboard(c: Context) = p(c).getBoolean("auto_keyboard", false)
    fun setAutoKeyboard(c: Context, v: Boolean) { p(c).edit().putBoolean("auto_keyboard", v).apply() }

    // All apps view: a list, or a grid (the size is kept while the list is selected)
    const val MIN_GRID_COLUMNS = 2
    const val MAX_GRID_COLUMNS = 7

    fun allAppsGrid(c: Context) = p(c).getBoolean("all_apps_grid", false)
    fun setAllAppsGrid(c: Context, v: Boolean) { p(c).edit().putBoolean("all_apps_grid", v).apply() }

    // List only: a grid of names without icons doesn't read well, so the grid always shows icons
    fun showAppIcons(c: Context) = p(c).getBoolean("show_app_icons", true)
    fun setShowAppIcons(c: Context, v: Boolean) { p(c).edit().putBoolean("show_app_icons", v).apply() }

    /** A-Z jump strip on the right of all apps. Off by default to keep the list clean. */
    fun showAlphabetScrubber(c: Context) = p(c).getBoolean("show_alphabet_scrubber", false)
    fun setShowAlphabetScrubber(c: Context, v: Boolean) { p(c).edit().putBoolean("show_alphabet_scrubber", v).apply() }

    fun allAppsColumns(c: Context) = p(c).getInt("all_apps_grid_columns", 4)
    fun setAllAppsColumns(c: Context, v: Int) { p(c).edit().putInt("all_apps_grid_columns", v).apply() }

    fun floatingKeyboardLeft(c: Context) = p(c).getBoolean("floating_keyboard_left", false)
    fun setFloatingKeyboardLeft(c: Context, v: Boolean) { p(c).edit().putBoolean("floating_keyboard_left", v).apply() }

    // --- Gestures: each stores a GestureActions code ("" = none) ---
    enum class Gesture(val key: String, val title: String) {
        DOUBLE_TAP("double_tap_action", "double tap"),
        LONG_PRESS("long_press_action", "long press"),
        SWIPE_LEFT("swipe_left_action", "swipe left"),
        SWIPE_RIGHT("swipe_right_action", "swipe right"),
        SWIPE_UP("swipe_up_action", "swipe up"),
        SWIPE_DOWN("swipe_down_action", "swipe down"),
    }

    private fun defaultGesture(g: Gesture) = when (g) {
        Gesture.DOUBLE_TAP -> GestureActions.LOCK
        Gesture.SWIPE_DOWN -> GestureActions.NOTIFICATIONS
        else -> ""
    }

    fun gesture(c: Context, g: Gesture): String = p(c).getString(g.key, defaultGesture(g)) ?: ""
    fun setGesture(c: Context, g: Gesture, v: String) { p(c).edit().putString(g.key, v).apply() }

    // --- Shortcuts other apps pinned to us ("add to home screen", Activity Launcher), a JSON array ---
    // Before 1.0.0 this was newline-separated "pkg|id|label" lines; the first read rewrites them as JSON.
    private const val PINNED_KEY = "pinned_shortcuts"

    fun pinnedShortcuts(c: Context): List<SavedShortcut> {
        val raw = p(c).getString(PINNED_KEY, "") ?: ""
        val list = SavedShortcut.decodeList(raw)
        if (raw.isNotBlank() && !SavedShortcut.isJsonList(raw)) writePinned(c, list)
        return list
    }

    fun addPinnedShortcut(c: Context, entry: SavedShortcut) {
        writePinned(c, pinnedShortcuts(c).filterNot { it.sameAs(entry) } + entry)
    }

    fun removePinnedShortcut(c: Context, entry: SavedShortcut) {
        writePinned(c, pinnedShortcuts(c).filterNot { it == entry })
    }

    private fun writePinned(c: Context, list: List<SavedShortcut>) {
        p(c).edit().putString(PINNED_KEY, SavedShortcut.encodeList(list)).apply()
    }

    fun homeTipShown(c: Context) = p(c).getBoolean("home_tip_shown", false)
    fun setHomeTipShown(c: Context) { p(c).edit().putBoolean("home_tip_shown", true).apply() }

    // --- Custom keywords: package -> keyword ---
    // Parsed once and cached; search reads this on every keystroke.
    private const val KEYWORDS_KEY = "app_keywords"
    private var keywordsCache: Map<String, String>? = null

    fun getKeywords(c: Context): Map<String, String> {
        keywordsCache?.let { return it }
        val json = p(c).getString(KEYWORDS_KEY, "{}") ?: "{}"
        val map = mutableMapOf<String, String>()
        try {
            val obj = JSONObject(json)
            obj.keys().forEach { map[it] = obj.getString(it) }
        } catch (_: Exception) {}
        keywordsCache = map
        return map
    }

    fun setKeyword(c: Context, pkg: String, keyword: String) {
        val map = getKeywords(c).toMutableMap()
        val k = keyword.trim().lowercase()
        if (k.isEmpty()) map.remove(pkg) else map[pkg] = k
        keywordsCache = map
        p(c).edit().putString(KEYWORDS_KEY, JSONObject(map as Map<*, *>).toString()).apply()
    }

    /** Drops keywords whose app is gone, so an uninstalled app doesn't keep "owning" its keyword. */
    fun pruneKeywords(c: Context, isGone: (String) -> Boolean) {
        val map = getKeywords(c)
        val keep = map.filterKeys { !isGone(it) }
        if (keep.size == map.size) return
        keywordsCache = keep
        p(c).edit().putString(KEYWORDS_KEY, JSONObject(keep as Map<*, *>).toString()).apply()
    }

    /** Package that already owns [keyword], if any (ignoring [exceptPkg]). */
    fun keywordOwner(c: Context, keyword: String, exceptPkg: String): String? =
        getKeywords(c).entries.firstOrNull { it.value == keyword.trim().lowercase() && it.key != exceptPkg }?.key

    // --- Hidden apps: set of package names ---
    private const val HIDDEN_KEY = "hidden_apps"
    private var hiddenCache: Set<String>? = null

    fun getHiddenApps(c: Context): Set<String> {
        hiddenCache?.let { return it }
        // Copy: the set returned by getStringSet must not be modified or kept
        val set = HashSet(p(c).getStringSet(HIDDEN_KEY, emptySet()) ?: emptySet())
        hiddenCache = set
        return set
    }

    fun setAppHidden(c: Context, pkg: String, hidden: Boolean) {
        val set = HashSet(getHiddenApps(c))
        if (hidden) set.add(pkg) else set.remove(pkg)
        hiddenCache = set
        p(c).edit().putStringSet(HIDDEN_KEY, set).apply()
    }

    // --- Font ---
    // Bundled Rajdhani weights, "mono", "clean", "system" (phone's font), "custom"
    fun fontStyle(c: Context): String =
        p(c).getString("font_style", FontManager.DEFAULT_STYLE) ?: FontManager.DEFAULT_STYLE
    fun setFontStyle(c: Context, v: String) { p(c).edit().putString("font_style", v).apply() }

    fun fontIsDefault(c: Context) =
        fontStyle(c) == FontManager.DEFAULT_STYLE && !fontBold(c) && fontSize(c) == FontManager.DEFAULT_SIZE

    fun resetFont(c: Context) {
        p(c).edit()
            .putString("font_style", FontManager.DEFAULT_STYLE)
            .putBoolean("font_bold", false)
            .putString("font_size", FontManager.DEFAULT_SIZE)
            .apply()
    }

    fun fontBold(c: Context) = p(c).getBoolean("font_bold", false)
    fun setFontBold(c: Context, v: Boolean) { p(c).edit().putBoolean("font_bold", v).apply() }

    // Display name of the stored custom font ("JetBrains Mono", or "" for an imported file)
    fun customFontName(c: Context): String = p(c).getString("custom_font_name", "") ?: ""
    fun setCustomFontName(c: Context, v: String) { p(c).edit().putString("custom_font_name", v).apply() }

    fun showScreenTime(c: Context) = p(c).getBoolean("show_screen_time", false)
    fun setShowScreenTime(c: Context, v: Boolean) { p(c).edit().putBoolean("show_screen_time", v).apply() }

    // "small", "default", or "large" (the default is large)
    fun fontSize(c: Context): String =
        p(c).getString("font_size", FontManager.DEFAULT_SIZE) ?: FontManager.DEFAULT_SIZE
    fun setFontSize(c: Context, v: String) { p(c).edit().putString("font_size", v).apply() }

    // "small", "default", "large"
    fun clockSize(c: Context): String = p(c).getString("clock_size", "default") ?: "default"
    fun setClockSize(c: Context, v: String) { p(c).edit().putString("clock_size", v).apply() }

    // Search mode: true = match from beginning only, false = match anywhere
    fun searchFromStart(c: Context) = p(c).getBoolean("search_from_start", true)
    /** An app with a keyword is searched by the keyword alone, not its name. Off by default. */
    fun keywordReplacesName(c: Context) = p(c).getBoolean("keyword_replaces_name", false)
    fun setKeywordReplacesName(c: Context, on: Boolean) { p(c).edit().putBoolean("keyword_replaces_name", on).apply() }
    fun setSearchFromStart(c: Context, v: Boolean) { p(c).edit().putBoolean("search_from_start", v).apply() }

    // --- Theme (chromekit 1.2): one of 11 themes, plus the Glass and Shadow toggles ---
    // The user colour slots (color_<slot>) are gone; [migrateToChromekit12] clears them once.
    private const val LEGACY_SEARCH_BOTTOM = "search_bottom"
    private const val THEME_ID = "theme_id"
    private const val THEME_GLASS = "theme_glass"
    private const val THEME_SHADOW = "theme_shadow"
    private const val THEME_SHARE = "theme_share"

    fun themeId(c: Context): String =
        p(c).getString(THEME_ID, null)?.let { LauncherThemes.find(it)?.id } ?: LauncherThemes.DEFAULT_ID
    fun setThemeId(c: Context, id: String) {
        p(c).edit().putString(THEME_ID, LauncherThemes.byId(id).id).apply()
        ActiveTheme.load(c)
        ThemeProvider.notifyChanged(c)
    }

    fun themeGlass(c: Context) = p(c).getBoolean(THEME_GLASS, LauncherThemes.GLASS_DEFAULT)
    fun setThemeGlass(c: Context, on: Boolean) {
        p(c).edit().putBoolean(THEME_GLASS, on).apply()
        ActiveTheme.load(c)
        ThemeProvider.notifyChanged(c)
    }

    fun themeShadow(c: Context) = p(c).getBoolean(THEME_SHADOW, LauncherThemes.SHADOW_DEFAULT)
    fun setThemeShadow(c: Context, on: Boolean) {
        p(c).edit().putBoolean(THEME_SHADOW, on).apply()
        ActiveTheme.load(c)
        ThemeProvider.notifyChanged(c)
    }

    /**
     * "Apply this theme to other Oni apps": theme, glass, Shadow, blur style, wallpaper and the
     * button style and size are shared through [ThemeProvider]. On by default (an untouched toggle
     * shares); an explicit off stays off.
     */
    fun themeShare(c: Context) = p(c).getBoolean(THEME_SHARE, THEME_SHARE_DEFAULT)
    const val THEME_SHARE_DEFAULT = true

    // Glass blur style: "plain" or "glass" (chromekit BlurStyle). Never chosen or unknown = glass.
    private const val BLUR_STYLE = "blur_style"
    fun blurStyle(c: Context): com.oni3xe.chromekit.views.BlurStyle =
        com.oni3xe.chromekit.views.BlurStyle.parse(p(c).getString(BLUR_STYLE, null))
    fun setBlurStyle(c: Context, style: com.oni3xe.chromekit.views.BlurStyle) {
        p(c).edit().putString(BLUR_STYLE, style.value).apply()
        ActiveTheme.load(c)
        ThemeProvider.notifyChanged(c)
    }

    /**
     * Button style and size, published with the theme. The kit default is Classic / Regular.
     * The launcher's own unstored default is Segmented / Regular, the same as
     * `ChromekitTheme(defaultButtonStyle = ButtonStyle.Segmented)` (and
     * `ChromekitThemeState.get(context, allowDebug, defaultButtonStyle = ButtonStyle.Segmented)`).
     * A stored id wins. An unknown stored id is Classic or Regular ([ButtonStyle.fromId]),
     * not this default.
     */
    private const val BUTTON_STYLE = "button_style"
    private const val BUTTON_SIZE = "button_size"
    val BUTTON_STYLE_DEFAULT: ButtonStyle = ButtonStyle.Segmented
    val BUTTON_SIZE_DEFAULT: ButtonSize = ButtonSize.Regular

    fun buttonStyleOf(stored: String?): ButtonStyle =
        if (stored == null) BUTTON_STYLE_DEFAULT else ButtonStyle.fromId(stored)

    fun buttonSizeOf(stored: String?): ButtonSize =
        if (stored == null) BUTTON_SIZE_DEFAULT else ButtonSize.fromId(stored)

    fun buttonStyle(c: Context): ButtonStyle = buttonStyleOf(p(c).getString(BUTTON_STYLE, null))

    fun setButtonStyle(c: Context, style: ButtonStyle) {
        p(c).edit().putString(BUTTON_STYLE, style.id).apply()
        ActiveTheme.load(c)
        ThemeProvider.notifyChanged(c)
    }

    fun buttonSize(c: Context): ButtonSize = buttonSizeOf(p(c).getString(BUTTON_SIZE, null))

    fun setButtonSize(c: Context, size: ButtonSize) {
        p(c).edit().putString(BUTTON_SIZE, size.id).apply()
        ActiveTheme.load(c)
        ThemeProvider.notifyChanged(c)
    }
    fun setThemeShare(c: Context, on: Boolean) {
        p(c).edit().putBoolean(THEME_SHARE, on).apply()
        ThemeProvider.notifyChanged(c)
    }

    // --- Glitch overlay (Appearance, launcher-only, not synced): off by default; type, strength 1-3,
    // frequency 1-3 (1 = the original cadence) and theme tint (off) ---
    private const val GLITCH_ON = "glitch_on"
    private const val GLITCH_TYPE = "glitch_type"
    private const val GLITCH_STRENGTH = "glitch_strength"
    const val GLITCH_DEFAULT_ON = false
    const val GLITCH_DEFAULT_STRENGTH = 1
    private const val GLITCH_FREQUENCY = "glitch_frequency"
    private const val GLITCH_TINT = "glitch_tint"
    /** Missing (installs from before round 13) or 1 = the original, rarer cadence. */
    const val GLITCH_DEFAULT_FREQUENCY = 1
    const val GLITCH_DEFAULT_TINT = false
    /** A stored frequency, clamped to 1..3 (no migration needed: a missing key reads as 1). */
    fun glitchFrequencyOf(raw: Int): Int = raw.coerceIn(com.oni3xe.chromekit.views.GlitchMath.MIN_FREQUENCY, com.oni3xe.chromekit.views.GlitchMath.MAX_FREQUENCY)

    fun glitchOn(c: Context) = p(c).getBoolean(GLITCH_ON, GLITCH_DEFAULT_ON)
    fun glitchType(c: Context): com.oni3xe.chromekit.views.GlitchType =
        com.oni3xe.chromekit.views.GlitchType.parse(p(c).getString(GLITCH_TYPE, null)) ?: com.oni3xe.chromekit.views.GlitchType.DEFAULT
    fun glitchStrength(c: Context): Int =
        p(c).getInt(GLITCH_STRENGTH, GLITCH_DEFAULT_STRENGTH)
            .coerceIn(com.oni3xe.chromekit.views.GlitchMath.MIN_STRENGTH, com.oni3xe.chromekit.views.GlitchMath.MAX_STRENGTH)
    fun glitchFrequency(c: Context): Int = glitchFrequencyOf(p(c).getInt(GLITCH_FREQUENCY, GLITCH_DEFAULT_FREQUENCY))
    fun glitchTint(c: Context): Boolean = p(c).getBoolean(GLITCH_TINT, GLITCH_DEFAULT_TINT)
    /** The overlay to draw, or null when off. */
    fun glitch(c: Context): com.oni3xe.chromekit.views.GlitchSpec? =
        glitchSpecOf(glitchOn(c), glitchType(c), glitchStrength(c), glitchFrequency(c), glitchTint(c))
    /** Every glitch pref into the overlay spec (pure, unit tested); the tint rides in the spec. */
    fun glitchSpecOf(on: Boolean, type: com.oni3xe.chromekit.views.GlitchType, strength: Int, frequency: Int, tint: Boolean): com.oni3xe.chromekit.views.GlitchSpec? =
        if (on) com.oni3xe.chromekit.views.GlitchSpec(type, strength, frequency, tint) else null
    fun setGlitchFrequency(c: Context, v: Int) { p(c).edit().putInt(GLITCH_FREQUENCY, glitchFrequencyOf(v)).apply() }
    fun setGlitchTint(c: Context, on: Boolean) { p(c).edit().putBoolean(GLITCH_TINT, on).apply() }
    fun setGlitchOn(c: Context, on: Boolean) { p(c).edit().putBoolean(GLITCH_ON, on).apply() }
    fun setGlitchType(c: Context, t: com.oni3xe.chromekit.views.GlitchType) {
        p(c).edit().putString(GLITCH_TYPE, t.value).apply()
    }
    fun setGlitchStrength(c: Context, v: Int) {
        p(c).edit().putInt(GLITCH_STRENGTH, v.coerceIn(com.oni3xe.chromekit.views.GlitchMath.MIN_STRENGTH, com.oni3xe.chromekit.views.GlitchMath.MAX_STRENGTH)).apply()
    }

    // --- Fresh-install defaults (round 14): KATANA, glass on, the appearance glitch overlay off.
    // Type (noise blocks), strength 2 and frequency 1 are seeded so turning the overlay on starts
    // there. Only for a brand-new install; an upgraded install keeps every saved value and the
    // old effective defaults for anything it never set. ---
    private const val FRESH_DEFAULTS_CHECKED = "fresh_defaults_checked"

    /** What a fresh install starts with (written once as real prefs, so later default changes can't move it). */
    val FRESH_DEFAULTS: Map<String, Any> = linkedMapOf(
        THEME_ID to LauncherThemes.DEFAULT_ID, // KATANA
        THEME_GLASS to true,
        GLITCH_ON to false,
        GLITCH_TYPE to com.oni3xe.chromekit.views.GlitchType.BLOCKS.value,
        GLITCH_STRENGTH to 2,
        GLITCH_FREQUENCY to 1,
    )

    /**
     * Fresh install: the prefs file is empty (nothing ever written, no migration flags) AND the
     * package was never updated (first install time == last update time). Either alone could misfire.
     */
    fun isFreshInstall(prefsEmpty: Boolean, firstInstallTime: Long, lastUpdateTime: Long): Boolean =
        prefsEmpty && firstInstallTime == lastUpdateTime

    /** The prefs to write on this start (pure, unit tested): [FRESH_DEFAULTS] once on a fresh install, else nothing. */
    fun freshDefaultsToWrite(alreadyChecked: Boolean, prefsEmpty: Boolean, firstInstallTime: Long, lastUpdateTime: Long): Map<String, Any> =
        if (!alreadyChecked && isFreshInstall(prefsEmpty, firstInstallTime, lastUpdateTime)) FRESH_DEFAULTS else emptyMap()

    /** Runs once per install, before anything else writes prefs (CybrApp.onCreate, Palette.ensureLoaded). */
    @Synchronized
    fun applyFreshInstallDefaults(c: Context) {
        val prefs = p(c)
        if (prefs.getBoolean(FRESH_DEFAULTS_CHECKED, false)) return
        val info = runCatching { c.packageManager.getPackageInfo(c.packageName, 0) }.getOrNull()
        val write = freshDefaultsToWrite(false, prefs.all.isEmpty(), info?.firstInstallTime ?: 0L, info?.lastUpdateTime ?: -1L)
        val e = prefs.edit()
        for ((k, v) in write) when (v) {
            is Boolean -> e.putBoolean(k, v)
            is Int -> e.putInt(k, v)
            is String -> e.putString(k, v)
        }
        e.putBoolean(FRESH_DEFAULTS_CHECKED, true).commit()
    }

    private const val MIGRATED_CHROMEKIT_12 = "migrated_chromekit_1_2"
    private const val MIGRATED_BACKGROUND_MODES = "migrated_background_modes"
    private const val MIGRATED_MEDIA_POSITION = "migrated_media_position"

    // --- Media controls position (Appearance) ---
    private const val MEDIA_POSITION = "media_position"
    /** Below the pinned apps (the original place). */
    const val MEDIA_BELOW_APPS = "apps"
    /** Under the search bar, in the same frame. */
    const val MEDIA_BELOW_SEARCH = "search"
    /** A centred popup, opened from the music button in the bottom bar. */
    const val MEDIA_POPUP = "popup"
    val MEDIA_POSITIONS = listOf(MEDIA_BELOW_APPS, MEDIA_BELOW_SEARCH, MEDIA_POPUP)

    fun mediaPosition(c: Context): String =
        p(c).getString(MEDIA_POSITION, null)?.takeIf { it in MEDIA_POSITIONS } ?: MEDIA_BELOW_APPS
    fun setMediaPosition(c: Context, v: String) {
        p(c).edit().putString(MEDIA_POSITION, v.takeIf { it in MEDIA_POSITIONS } ?: MEDIA_BELOW_APPS).apply()
    }
    private val LEGACY_COLOR_SLOTS = listOf(
        "background", "foreground", "muted", "accent", "border", "options", "clock", "task", "completed_task",
    )
    // The pre-1.2 default for icon tint, icon frame and sound bar (KATANA red)
    private const val LEGACY_DEFAULT_RED = com.oni3xe.cybrlauncher.chromekit.Tokens.Hex.RED

    /**
     * One-time move to chromekit 1.2, run before anything reads the palette: drops the old
     * colour slots (everyone starts on KATANA), moves the removed icon shapes (original, squircle)
     * to rounded square, lets icon tint / frame / sound bar colours that were never changed follow
     * the theme.
     */
    fun migrateToChromekit12(c: Context) {
        val prefs = p(c)
        // The search bar is always at the top now (the bottom option is gone): drop the old pref.
        // Outside the one-time flag, so installs that already migrated drop it too.
        if (prefs.contains(LEGACY_SEARCH_BOTTOM)) prefs.edit().remove(LEGACY_SEARCH_BOTTOM).apply()
        // The noise slider is gone (the glass blur style has a fixed fine grain): drop the old pref.
        if (prefs.contains(LEGACY_WALLPAPER_NOISE)) prefs.edit().remove(LEGACY_WALLPAPER_NOISE).apply()
        // Background image, four modes: an imported photo stays "import", everything else (incl.
        // the old "none") becomes the default wallpaper. Media controls: everyone starts below the
        // apps (the old place). Each runs once, on its own flag.
        if (!prefs.getBoolean(MIGRATED_BACKGROUND_MODES, false)) {
            prefs.edit()
                .putString(WALLPAPER_MODE, Wallpaper.migratedMode(prefs.getString(WALLPAPER_MODE, null), Wallpaper.customFile(c).exists()))
                .putBoolean(MIGRATED_BACKGROUND_MODES, true)
                .apply()
        }
        if (!prefs.getBoolean(MIGRATED_MEDIA_POSITION, false)) {
            prefs.edit().putString(MEDIA_POSITION, MEDIA_BELOW_APPS).putBoolean(MIGRATED_MEDIA_POSITION, true).apply()
        }
        if (prefs.getBoolean(MIGRATED_CHROMEKIT_12, false)) return
        val e = prefs.edit()
        LEGACY_COLOR_SLOTS.forEach { e.remove("color_$it") }
        e.putString(THEME_ID, LauncherThemes.DEFAULT_ID)
        when (prefs.getString("icon_shape", null)) {
            "original", "squircle" -> e.putString("icon_shape", IconStyle.SHAPE_ROUNDED)
        }
        for (key in listOf("icon_tint_hex", "icon_frame_hex", "sound_bar_color")) {
            val v = prefs.getString(key, null) ?: continue
            if (Palette.parseHex(v) == Palette.parseHex(LEGACY_DEFAULT_RED)) e.remove(key)
        }
        e.putBoolean(MIGRATED_CHROMEKIT_12, true)
        e.commit()
        Palette.clearCache()
    }

    private const val WALLPAPER_MODE = "wallpaper_mode"
    private const val WALLPAPER_OPACITY = "wallpaper_opacity"
    private const val WALLPAPER_BLUR = "wallpaper_blur"
    /** The removed noise slider's key; [migrateToChromekit12] deletes it. */
    private const val LEGACY_WALLPAPER_NOISE = "wallpaper_noise"

    fun wallpaperMode(c: Context): String =
        p(c).getString(WALLPAPER_MODE, null)?.takeIf { it in Wallpaper.MODES } ?: Wallpaper.MODE_DEFAULT

    fun setWallpaperMode(c: Context, mode: String) {
        p(c).edit().putString(WALLPAPER_MODE, mode).apply()
        ThemeProvider.notifyChanged(c)
    }

    fun wallpaperOpacity(c: Context) =
        p(c).getInt(WALLPAPER_OPACITY, Wallpaper.DEFAULT_OPACITY).coerceIn(0, 100)

    fun setWallpaperOpacity(c: Context, value: Int) {
        p(c).edit().putInt(WALLPAPER_OPACITY, value.coerceIn(0, 100)).apply()
    }

    fun wallpaperBlur(c: Context) =
        p(c).getInt(WALLPAPER_BLUR, Wallpaper.DEFAULT_BLUR).coerceIn(0, 100)

    fun setWallpaperBlur(c: Context, value: Int) {
        p(c).edit().putInt(WALLPAPER_BLUR, value.coerceIn(0, 100)).apply()
    }

    fun wallpaperIsDefault(c: Context) =
        wallpaperMode(c) == Wallpaper.MODE_DEFAULT &&
            wallpaperOpacity(c) == Wallpaper.DEFAULT_OPACITY &&
            wallpaperBlur(c) == Wallpaper.DEFAULT_BLUR

    fun resetWallpaper(c: Context) {
        p(c).edit()
            .putString(WALLPAPER_MODE, Wallpaper.MODE_DEFAULT)
            .putInt(WALLPAPER_OPACITY, Wallpaper.DEFAULT_OPACITY)
            .putInt(WALLPAPER_BLUR, Wallpaper.DEFAULT_BLUR)
            .apply()
    }

    // --- Sound bar (now-playing visualizer) ---
    // Colours below are null (unset) by default: they follow the theme's primary colour until
    // the user types one.
    const val DEFAULT_SOUND_BAR_HEIGHT = 48
    const val MIN_SOUND_BAR_HEIGHT = 24
    const val MAX_SOUND_BAR_HEIGHT = 120

    fun showSoundBar(c: Context) = p(c).getBoolean("show_sound_bar", false)
    fun setShowSoundBar(c: Context, v: Boolean) { p(c).edit().putBoolean("show_sound_bar", v).apply() }

    /** The user's sound bar colour, or null to follow the theme. */
    fun soundBarColorHex(c: Context): String? = p(c).getString("sound_bar_color", null)?.takeIf { Palette.parseHex(it) != null }

    fun soundBarColor(c: Context): Int = soundBarColorHex(c)?.let { Palette.parseHex(it) } ?: ThemeColor.RED

    /** The theme's primary colour clears it (follow the theme again). */
    fun setSoundBarColor(c: Context, hex: String) {
        val parsed = Palette.parseHex(hex) ?: return
        if (parsed == ThemeColor.RED) p(c).edit().remove("sound_bar_color").apply()
        else p(c).edit().putString("sound_bar_color", Palette.formatHex(parsed)).apply()
    }

    fun soundBarHeight(c: Context) =
        p(c).getInt("sound_bar_height", DEFAULT_SOUND_BAR_HEIGHT).coerceIn(MIN_SOUND_BAR_HEIGHT, MAX_SOUND_BAR_HEIGHT)

    fun setSoundBarHeight(c: Context, v: Int) {
        p(c).edit().putInt("sound_bar_height", v.coerceIn(MIN_SOUND_BAR_HEIGHT, MAX_SOUND_BAR_HEIGHT)).apply()
    }

    fun soundBarAppearanceIsDefault(c: Context) =
        soundBarColorHex(c) == null && soundBarHeight(c) == DEFAULT_SOUND_BAR_HEIGHT

    fun resetSoundBarAppearance(c: Context) {
        p(c).edit()
            .remove("sound_bar_color")
            .putInt("sound_bar_height", DEFAULT_SOUND_BAR_HEIGHT)
            .apply()
    }

    // --- Icon colour and shape ---
    fun iconColorMode(c: Context): String = p(c).getString("icon_color_mode", IconStyle.COLOR_TINT) ?: IconStyle.COLOR_TINT
    fun setIconColorMode(c: Context, v: String) { p(c).edit().putString("icon_color_mode", v).apply() }

    /** The user's icon tint, or null to follow the theme's primary colour. */
    fun iconTintHex(c: Context): String? = p(c).getString("icon_tint_hex", null)?.takeIf { IconStyle.parseHex(it) != null }
    /** The theme's primary colour clears it (follow the theme again). */
    fun setIconTintHex(c: Context, v: String) = setOrFollowTheme(c, "icon_tint_hex", v)
    fun iconTint(c: Context): Int = iconTintHex(c)?.let { IconStyle.parseHex(it) } ?: ThemeColor.RED

    /** rounded square, circle or square; anything else (a removed shape) reads as rounded square. */
    fun iconShape(c: Context): String =
        p(c).getString("icon_shape", IconStyle.SHAPE_SQUARE)?.takeIf { it in IconStyle.SHAPES } ?: IconStyle.SHAPE_ROUNDED
    fun setIconShape(c: Context, v: String) { p(c).edit().putString("icon_shape", v).apply() }

    fun iconFrameEnabled(c: Context) = p(c).getBoolean("icon_frame", IconStyle.DEFAULT_FRAME_ON)
    fun setIconFrameEnabled(c: Context, on: Boolean) { p(c).edit().putBoolean("icon_frame", on).apply() }

    /** The user's icon frame colour, or null to follow the theme's primary colour. */
    fun iconFrameHex(c: Context): String? = p(c).getString("icon_frame_hex", null)?.takeIf { IconStyle.parseHex(it) != null }
    fun setIconFrameHex(c: Context, v: String) = setOrFollowTheme(c, "icon_frame_hex", v)

    private fun setOrFollowTheme(c: Context, key: String, hex: String) {
        val parsed = IconStyle.parseHex(hex) ?: return
        if (parsed == ThemeColor.RED) p(c).edit().remove(key).apply()
        else p(c).edit().putString(key, IconStyle.formatHex(parsed)).apply()
    }
    fun iconFrame(c: Context): Int = iconFrameHex(c)?.let { IconStyle.parseHex(it) } ?: ThemeColor.RED

    fun iconStyleIsDefault(c: Context): Boolean =
        iconColorMode(c) == IconStyle.COLOR_TINT && iconTintHex(c) == null &&
            iconShape(c) == IconStyle.SHAPE_SQUARE &&
            iconFrameEnabled(c) == IconStyle.DEFAULT_FRAME_ON && iconFrameHex(c) == null

    fun resetIconStyle(c: Context) {
        p(c).edit()
            .putString("icon_color_mode", IconStyle.COLOR_TINT)
            .remove("icon_tint_hex")
            .putString("icon_shape", IconStyle.SHAPE_SQUARE)
            .putBoolean("icon_frame", IconStyle.DEFAULT_FRAME_ON)
            .remove("icon_frame_hex")
            .apply()
    }

    // --- Pinned favorites: ordered app keys, at most five ---
    private const val FAVORITES_KEY = "favorite_pins"
    const val MAX_FAVORITES = 5
    private var favoritesCache: List<String>? = null

    fun getFavorites(c: Context): List<String> {
        favoritesCache?.let { return it }
        val list = parseFavorites(p(c).getString(FAVORITES_KEY, null))
        favoritesCache = list
        return list
    }

    fun isFavorite(c: Context, key: String) = key in getFavorites(c)

    /** Pins [key] at the end. Returns false when five are already pinned (and this one isn't among them). */
    fun pinFavorite(c: Context, key: String): Boolean {
        val list = getFavorites(c)
        if (key in list) return true
        if (list.size >= MAX_FAVORITES) return false
        saveFavorites(c, list + key)
        return true
    }

    fun unpinFavorite(c: Context, key: String) {
        val list = getFavorites(c)
        val keep = list.filter { it != key }
        if (keep.size == list.size) return
        saveFavorites(c, keep)
    }

    fun pruneFavorites(c: Context, isGone: (String) -> Boolean) {
        val list = getFavorites(c)
        val keep = list.filter { !isGone(it) }
        if (keep.size == list.size) return
        saveFavorites(c, keep)
    }

    private fun parseFavorites(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotEmpty() } }
                .distinct()
                .take(MAX_FAVORITES)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveFavorites(c: Context, keys: List<String>) {
        val list = keys.distinct().take(MAX_FAVORITES)
        favoritesCache = list
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        p(c).edit().putString(FAVORITES_KEY, arr.toString()).apply()
    }
}
