package com.oni3xe.cybrlauncher

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

object Prefs {
    private const val P = "launcher_prefs"

    private fun p(c: Context) = c.getSharedPreferences(P, Context.MODE_PRIVATE)

    fun registerListener(c: Context, l: SharedPreferences.OnSharedPreferenceChangeListener) =
        p(c).registerOnSharedPreferenceChangeListener(l)
    fun unregisterListener(c: Context, l: SharedPreferences.OnSharedPreferenceChangeListener) =
        p(c).unregisterOnSharedPreferenceChangeListener(l)

    fun showMusic(c: Context) = p(c).getBoolean("show_music", false)
    fun setShowMusic(c: Context, v: Boolean) { p(c).edit().putBoolean("show_music", v).apply() }

    // Now-playing pop-up on the home screen (collapsed by default)
    fun mediaPanelExpanded(c: Context) = p(c).getBoolean("media_panel_expanded", false)
    fun setMediaPanelExpanded(c: Context, v: Boolean) { p(c).edit().putBoolean("media_panel_expanded", v).apply() }

    fun autoDelay(c: Context) = p(c).getLong("auto_delay", 100L)
    fun setAutoDelay(c: Context, v: Long) { p(c).edit().putLong("auto_delay", v).apply() }

    fun use24hClock(c: Context) = p(c).getBoolean("use_24h", false)
    fun setUse24hClock(c: Context, v: Boolean) { p(c).edit().putBoolean("use_24h", v).apply() }

    fun isFirstLaunch(c: Context) = !p(c).getBoolean("first_launch_done", false)
    fun setFirstLaunchDone(c: Context) { p(c).edit().putBoolean("first_launch_done", true).apply() }


    fun searchAtBottom(c: Context) = p(c).getBoolean("search_bottom", false)
    fun setSearchAtBottom(c: Context, v: Boolean) { p(c).edit().putBoolean("search_bottom", v).apply() }

    // --- What's on the home screen ---
    fun showClock(c: Context) = p(c).getBoolean("show_clock", true)
    fun setShowClock(c: Context, v: Boolean) { p(c).edit().putBoolean("show_clock", v).apply() }

    fun showDate(c: Context) = p(c).getBoolean("show_date", true)
    fun setShowDate(c: Context, v: Boolean) { p(c).edit().putBoolean("show_date", v).apply() }

    // Off by default: used/total memory in the top corner, for those who like the look
    fun showRam(c: Context) = p(c).getBoolean("show_ram", false)
    fun setShowRam(c: Context, v: Boolean) { p(c).edit().putBoolean("show_ram", v).apply() }

    fun showTodo(c: Context) = p(c).getBoolean("show_todo", true)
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

    fun autoKeyboard(c: Context) = p(c).getBoolean("auto_keyboard", true)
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

    // --- Shortcuts other apps pinned to us ("add to home screen", Activity Launcher): "pkg|id|label" ---
    private const val PINNED_KEY = "pinned_shortcuts"

    fun pinnedShortcuts(c: Context): List<String> =
        (p(c).getString(PINNED_KEY, "") ?: "").split('\n').filter { it.isNotBlank() }

    fun addPinnedShortcut(c: Context, entry: String) {
        val list = pinnedShortcuts(c).filterNot { it.substringBeforeLast('|') == entry.substringBeforeLast('|') } + entry
        p(c).edit().putString(PINNED_KEY, list.joinToString("\n")).apply()
    }

    fun removePinnedShortcut(c: Context, entry: String) {
        p(c).edit().putString(PINNED_KEY, pinnedShortcuts(c).filterNot { it == entry }.joinToString("\n")).apply()
    }

    fun homeTipShown(c: Context) = p(c).getBoolean("home_tip_shown", false)
    fun setHomeTipShown(c: Context) { p(c).edit().putBoolean("home_tip_shown", true).apply() }

    fun musicTipShown(c: Context) = p(c).getBoolean("music_tip_shown", false)
    fun setMusicTipShown(c: Context) { p(c).edit().putBoolean("music_tip_shown", true).apply() }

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

    fun customFontPath(c: Context): String = p(c).getString("custom_font_path", "") ?: ""
    fun setCustomFontPath(c: Context, v: String) { p(c).edit().putString("custom_font_path", v).apply() }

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

    // --- Colours (hex in [Palette] slots) ---
    private fun colorKey(slot: String) = "color_$slot"

    fun colorHex(c: Context, slot: String): String {
        val stored = p(c).getString(colorKey(slot), null)
        return if (stored.isNullOrBlank()) Palette.defaultHex(slot) else stored
    }

    fun color(c: Context, slot: String): Int =
        Palette.parseHex(colorHex(c, slot)) ?: Palette.parseHex(Palette.defaultHex(slot))!!

    fun setColor(c: Context, slot: String, hex: String) {
        val parsed = Palette.parseHex(hex) ?: return
        p(c).edit().putString(colorKey(slot), Palette.formatHex(parsed)).apply()
        Palette.clearCache()
    }

    fun resetColors(c: Context) {
        val e = p(c).edit()
        Palette.SLOTS.forEach { e.remove(colorKey(it)) }
        e.apply()
        Palette.clearCache()
    }

    fun isColorDefault(c: Context, slot: String): Boolean {
        val stored = p(c).getString(colorKey(slot), null) ?: return true
        val a = Palette.parseHex(stored) ?: return true
        val b = Palette.parseHex(Palette.defaultHex(slot)) ?: return true
        return a == b
    }

    fun colorsAreDefault(c: Context) = Palette.SLOTS.all { isColorDefault(c, it) }

    private const val WALLPAPER_MODE = "wallpaper_mode"
    private const val WALLPAPER_OPACITY = "wallpaper_opacity"
    private const val WALLPAPER_BLUR = "wallpaper_blur"
    private const val WALLPAPER_NOISE = "wallpaper_noise"

    fun wallpaperMode(c: Context) =
        p(c).getString(WALLPAPER_MODE, Wallpaper.MODE_DEFAULT) ?: Wallpaper.MODE_DEFAULT

    fun setWallpaperMode(c: Context, mode: String) {
        p(c).edit().putString(WALLPAPER_MODE, mode).apply()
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

    fun wallpaperNoise(c: Context) =
        p(c).getInt(WALLPAPER_NOISE, Wallpaper.DEFAULT_NOISE).coerceIn(0, 100)

    fun setWallpaperNoise(c: Context, value: Int) {
        p(c).edit().putInt(WALLPAPER_NOISE, value.coerceIn(0, 100)).apply()
    }

    fun wallpaperIsDefault(c: Context) =
        wallpaperMode(c) == Wallpaper.MODE_DEFAULT &&
            wallpaperOpacity(c) == Wallpaper.DEFAULT_OPACITY &&
            wallpaperBlur(c) == Wallpaper.DEFAULT_BLUR &&
            wallpaperNoise(c) == Wallpaper.DEFAULT_NOISE

    fun resetWallpaper(c: Context) {
        p(c).edit()
            .putString(WALLPAPER_MODE, Wallpaper.MODE_DEFAULT)
            .putInt(WALLPAPER_OPACITY, Wallpaper.DEFAULT_OPACITY)
            .putInt(WALLPAPER_BLUR, Wallpaper.DEFAULT_BLUR)
            .putInt(WALLPAPER_NOISE, Wallpaper.DEFAULT_NOISE)
            .apply()
    }

    // --- Sound bar (now-playing visualizer) ---
    const val DEFAULT_SOUND_BAR_COLOR = com.oni3xe.cybrlauncher.chromekit.Tokens.Hex.RED
    const val DEFAULT_SOUND_BAR_HEIGHT = 48
    const val MIN_SOUND_BAR_HEIGHT = 24
    const val MAX_SOUND_BAR_HEIGHT = 120

    fun showSoundBar(c: Context) = p(c).getBoolean("show_sound_bar", false)
    fun setShowSoundBar(c: Context, v: Boolean) { p(c).edit().putBoolean("show_sound_bar", v).apply() }

    fun soundBarColorHex(c: Context): String =
        p(c).getString("sound_bar_color", DEFAULT_SOUND_BAR_COLOR) ?: DEFAULT_SOUND_BAR_COLOR

    fun soundBarColor(c: Context): Int =
        Palette.parseHex(soundBarColorHex(c)) ?: Palette.parseHex(DEFAULT_SOUND_BAR_COLOR)!!

    fun setSoundBarColor(c: Context, hex: String) {
        val parsed = Palette.parseHex(hex) ?: return
        p(c).edit().putString("sound_bar_color", Palette.formatHex(parsed)).apply()
    }

    fun soundBarHeight(c: Context) =
        p(c).getInt("sound_bar_height", DEFAULT_SOUND_BAR_HEIGHT).coerceIn(MIN_SOUND_BAR_HEIGHT, MAX_SOUND_BAR_HEIGHT)

    fun setSoundBarHeight(c: Context, v: Int) {
        p(c).edit().putInt("sound_bar_height", v.coerceIn(MIN_SOUND_BAR_HEIGHT, MAX_SOUND_BAR_HEIGHT)).apply()
    }

    fun soundBarAppearanceIsDefault(c: Context): Boolean {
        val a = Palette.parseHex(soundBarColorHex(c)) ?: return true
        val b = Palette.parseHex(DEFAULT_SOUND_BAR_COLOR) ?: return true
        return a == b && soundBarHeight(c) == DEFAULT_SOUND_BAR_HEIGHT
    }

    fun resetSoundBarAppearance(c: Context) {
        p(c).edit()
            .remove("sound_bar_color")
            .putInt("sound_bar_height", DEFAULT_SOUND_BAR_HEIGHT)
            .apply()
    }

    // --- Icon colour and shape ---
    fun iconColorMode(c: Context): String = p(c).getString("icon_color_mode", IconStyle.COLOR_TINT) ?: IconStyle.COLOR_TINT
    fun setIconColorMode(c: Context, v: String) { p(c).edit().putString("icon_color_mode", v).apply() }

    fun iconTintHex(c: Context): String = p(c).getString("icon_tint_hex", IconStyle.DEFAULT_TINT) ?: IconStyle.DEFAULT_TINT
    fun setIconTintHex(c: Context, v: String) { p(c).edit().putString("icon_tint_hex", v).apply() }

    fun iconShape(c: Context): String = p(c).getString("icon_shape", IconStyle.SHAPE_SQUARE) ?: IconStyle.SHAPE_SQUARE
    fun setIconShape(c: Context, v: String) { p(c).edit().putString("icon_shape", v).apply() }

    fun iconFrameEnabled(c: Context) = p(c).getBoolean("icon_frame", IconStyle.DEFAULT_FRAME_ON)
    fun setIconFrameEnabled(c: Context, on: Boolean) { p(c).edit().putBoolean("icon_frame", on).apply() }

    fun iconFrameHex(c: Context): String = p(c).getString("icon_frame_hex", IconStyle.DEFAULT_FRAME) ?: IconStyle.DEFAULT_FRAME
    fun setIconFrameHex(c: Context, v: String) { p(c).edit().putString("icon_frame_hex", v).apply() }

    fun iconStyleIsDefault(c: Context): Boolean {
        val tint = IconStyle.parseHex(iconTintHex(c))
        val expected = IconStyle.parseHex(IconStyle.DEFAULT_TINT)
        val frame = IconStyle.parseHex(iconFrameHex(c))
        val expectedFrame = IconStyle.parseHex(IconStyle.DEFAULT_FRAME)
        return iconColorMode(c) == IconStyle.COLOR_TINT &&
            tint != null && tint == expected &&
            iconShape(c) == IconStyle.SHAPE_SQUARE &&
            iconFrameEnabled(c) == IconStyle.DEFAULT_FRAME_ON &&
            frame != null && frame == expectedFrame
    }

    fun resetIconStyle(c: Context) {
        p(c).edit()
            .putString("icon_color_mode", IconStyle.COLOR_TINT)
            .putString("icon_tint_hex", IconStyle.DEFAULT_TINT)
            .putString("icon_shape", IconStyle.SHAPE_SQUARE)
            .putBoolean("icon_frame", IconStyle.DEFAULT_FRAME_ON)
            .putString("icon_frame_hex", IconStyle.DEFAULT_FRAME)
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
