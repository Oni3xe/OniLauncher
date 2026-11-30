package com.oni3xe.cybrlauncher

import com.oni3xe.cybrlauncher.chromekit.theme.ActiveTheme
import com.oni3xe.cybrlauncher.chromekit.theme.LauncherThemes
import com.oni3xe.cybrlauncher.chromekit.theme.ThemeColor
import com.oni3xe.cybrlauncher.chromekit.theme.ThemeRole
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.style.ReplacementSpan
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.oni3xe.cybrlauncher.chromekit.HudAction
import com.oni3xe.cybrlauncher.chromekit.HudActionBar
import com.oni3xe.cybrlauncher.chromekit.HudPress
import com.oni3xe.cybrlauncher.chromekit.HudToast
import com.oni3xe.cybrlauncher.chromekit.Tokens

class SettingsActivity : AppCompatActivity(), TokensOnlyScreen {

    private val delaySteps = longArrayOf(0, 100, 200, 300, 404, 500, 600)
    private val sizes = arrayOf("small", "default", "large")

    private lateinit var rows: LinearLayout
    /** The chamfered panel that [row] adds to; [section] starts a new one. */
    private var panel: LinearLayout? = null
    private val screenFrame = ChamferedFrame()
    // Run on every refresh, to show the current values
    private val updaters = mutableListOf<() -> Unit>()

    private val fontPickerLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@registerForActivityResult
        if (FontManager.copyFontToInternal(this, uri)) {
            Prefs.setCustomFontName(this, "")
            Prefs.setFontStyle(this, "custom")
            FontManager.clearCache()
            refresh()
            toast("font imported")
        } else {
            toast("not a valid font file (.ttf / .otf)", error = true)
        }
    }

    private val wallpaperPicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@registerForActivityResult
        Wallpaper.import(this, uri) { ok ->
            if (ok) {
                refresh()
                toast("background image set")
            } else {
                toast("couldn't load that image", error = true)
            }
        }
    }

    private val recordAudioPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // Denial leaves the visualizer off. A stand-in animation would look like it was reading audio.
        Prefs.setShowSoundBar(this, granted)
        refresh()
        if (!granted) explainSoundBarDenied()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Palette.applyWindow(this)
        setContentView(R.layout.activity_settings)
        val page = intent.getStringExtra(EXTRA_PAGE)
        HeaderDividerHost.bindHeader(findViewById(R.id.headerBar), "// SETTINGS", page?.uppercase() ?: "")

        rows = findViewById(R.id.settingsRows)
        HudScreen.frame(findViewById(R.id.settingsScreen), screenFrame)

        // Settings can be opened before the launcher loaded apps (e.g. process restart)
        AppRepository.init(this)

        setUpBar(page)
        when (page) {
            PAGE_SEARCH -> addSearchRows()
            PAGE_HOME -> { addHomeRows(); addButtonRows() }
            PAGE_APPEARANCE -> addAppearanceRows()
            else -> addMainRows()
        }
        // Layout colours (@color/cybr_*) in the active theme
        Palette.applyTokens(findViewById(android.R.id.content))
        themeVersion = ActiveTheme.version
        // Appearance: the glitch effect previews here too, over the settings screen
        if (page == PAGE_APPEARANCE) {
            glitchPreview = com.oni3xe.chromekit.views.GlitchOverlayView(this).also {
                addContentView(it, android.view.ViewGroup.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT))
            }
        }
    }

    private var glitchPreview: com.oni3xe.chromekit.views.GlitchOverlayView? = null

    /** Shows the current glitch setting over this page; [burst] plays one straight away (after a change). */
    private fun applyGlitchPreview(burst: Boolean) {
        val v = glitchPreview ?: return
        val spec = Prefs.glitch(this)
        v.primary = ThemeColor.RED
        v.secondary = ThemeColor.CYAN
        // Visible first, then the spec, so it can start at once
        v.visibility = if (spec == null) android.view.View.GONE else android.view.View.VISIBLE
        v.spec = spec
        if (burst && spec != null) v.burstNow()
    }

    /** The theme this screen was drawn in; a change made on another page recreates it on return. */
    private var themeVersion = -1

    override fun onResume() {
        super.onResume()
        ActiveTheme.load(this)
        if (themeVersion != -1 && themeVersion != ActiveTheme.version) { recreate(); return }
        // Permissions / default launcher may have changed while we were in system settings
        refresh()
        applyGlitchPreview(burst = false)
    }

    private fun refresh() {
        updaters.forEach { it() }
        // chromekit 1.1: Settings chrome is tokens only (never the user palette, so never white);
        // the window keeps the background image / colour, and the screen fills surface.1 without one.
        HudScreen.refresh(this, screenFrame)
    }

    /** One action bar row: [ BACK ]. Pages open from the main menu; the source links are in ABOUT. */
    @Suppress("UNUSED_PARAMETER")
    private fun setUpBar(page: String?) {
        findViewById<HudActionBar>(R.id.settingsBar).setActions(listOf(HudAction("back") {
            HeaderDividerHost.pulseHeader()
            finish()
        }))
    }

    private fun openUrl(url: String) = openUrl(this, url)

    private fun toast(message: String, error: Boolean = false) =
        HudToast.show(this, message, error, findViewById(R.id.settingsBar))

    /** A section label (caps, text.muted) at the end of the rows. */
    private fun sectionLabel(title: String) {
        val dp = resources.displayMetrics.density
        rows.addView(TextView(this).apply {
            text = title.uppercase()
            setTextColor(ThemeColor.TEXT_MUTED)
            textSize = Tokens.Type.CAPTION_SP
            letterSpacing = Tokens.Type.SECTION_TRACKING_SP / Tokens.Type.CAPTION_SP
            try { typeface = resources.getFont(R.font.rajdhani_semibold) } catch (_: Exception) {}
            setPadding(0, (Tokens.Space.S16 * dp).toInt(), 0, (Tokens.Space.S8 * dp).toInt())
        })
    }

    /** Starts a new chamfered panel, with a section label above it when [title] is given. */
    private fun section(title: String?): LinearLayout {
        val dp = resources.displayMetrics.density
        if (title != null) sectionLabel(title)
        val p = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        rows.addView(p, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            if (title == null) topMargin = (Tokens.Space.S12 * dp).toInt()
        })
        // After addView: the panel sets its own side margins
        framePanel(p)
        panel = p
        return p
    }

    /** chromekit panel: scrim fill, 1dp red.dim frame, the panel cut on the top-start and bottom-end corners. */
    private fun framePanel(v: View) = HudScreen.panel(v)

    private fun addRow(v: View) {
        val p = panel ?: section(null)
        if (p.childCount > 0) p.addView(divider())
        p.addView(v)
    }

    /** Value colours: toggles read [x] in cyan or [ ] in red.dim; links (→) are red; values cyan. */
    private fun paintState(stateView: TextView) {
        val t = stateView.text.toString()
        // Resting colour: a tap repaints this while its row is still latched pressed (#21)
        HudPress.setRestingTextColor(stateView, when {
            t.startsWith(OFF) -> ThemeColor.RED_DIM
            t == "→" -> ThemeRole.COMMAND
            else -> ThemeRole.READOUT
        })
    }

    // --- Rows ---

    private fun row(label: String, state: () -> String, onClick: () -> Unit): View {
        val v = LayoutInflater.from(this).inflate(R.layout.item_hud_row, rows, false)
        val stateView = v.findViewById<TextView>(R.id.rowState)
        stateView.maxWidth = (resources.displayMetrics.widthPixels * 0.45f).toInt()
        v.findViewById<TextView>(R.id.rowLabel).text = label
        updaters += { stateView.text = state(); paintState(stateView) }
        v.setOnClickListener { HeaderDividerHost.pulseHeader(); onClick() }
        HudPress.row(v)
        addRow(v)
        return v
    }

    /**
     * One of the line icons at the start of a row's value, inside its brackets ("[✓ set]"), sized to
     * the text. It goes in the text: the value view spans the row, so a compound drawable would sit
     * next to the label instead.
     */
    private fun setStateIcon(stateView: TextView, res: Int) {
        val d = ContextCompat.getDrawable(this, res)?.mutate() ?: return
        val size = (stateView.textSize * 1.3f).toInt()
        d.setBounds(0, 0, size, size)
        d.setTint(HudPress.restingTextColor(stateView))
        // No space after it: the icon's own padding already spaces it like the "[" before it
        val value = stateView.text.toString().removePrefix("[")
        stateView.text = SpannableStringBuilder("[").append(" ", CenteredIconSpan(d), 0).append(value)
    }

    private fun divider() = HudScreen.divider(this)

    private fun toggle(label: String, get: () -> Boolean, set: (Boolean) -> Unit) =
        row(label, { if (get()) ON else OFF }) { set(!get()); refresh() }

    /** A row that opens one of the pages below. */
    private fun pageRow(page: String) = row(page, { "→" }) {
        startActivity(Intent(this, SettingsActivity::class.java).putExtra(EXTRA_PAGE, page))
    }

    // --- Pages ---

    private fun addMainRows() {
        section("launcher")
        // One row: sets default when we aren't, lets you switch away when we are
        val defaultRow = row("default launcher", { if (isDefaultLauncher()) "[set]" else "→" }) {
            if (isDefaultLauncher()) {
                CyberDialog.confirm(this, title = "change default launcher",
                    message = "this will open android's home app settings where you can select a different launcher.",
                    positiveText = "open", negativeText = "cancel",
                    onPositive = { openHomeSettings() }
                )
            } else openHomeSettings()
        }
        updaters += {
            val isDefault = isDefaultLauncher()
            defaultRow.findViewById<TextView>(R.id.rowLabel).text = if (isDefault) "default launcher" else "set as default launcher"
            if (isDefault) setStateIcon(defaultRow.findViewById(R.id.rowState), R.drawable.ic_check)
        }

        pageRow(PAGE_SEARCH)
        pageRow(PAGE_HOME)
        section("more")
        pageRow(PAGE_APPEARANCE)
        row("gestures", { "→" }) { startActivity(Intent(this, GesturesActivity::class.java)) }

        // ABOUT: the credits and the source links (formerly in the [ ... ] menu)
        sectionLabel("about")
        findViewById<View>(R.id.creditsGroup).apply {
            visibility = View.VISIBLE
            framePanel(this)
        }
        findViewById<TextView>(R.id.versionText).text = getString(R.string.app_name) + " v" + try {
            packageManager.getPackageInfo(packageName, 0).versionName
        } catch (_: PackageManager.NameNotFoundException) { "?" }
        findViewById<View>(R.id.githubBtn).apply { HudPress.row(this); setOnClickListener { HeaderDividerHost.pulseHeader(); openUrl(REPO_URL) } }
        findViewById<View>(R.id.cybrlauncherGithubBtn).apply { HudPress.row(this); setOnClickListener { HeaderDividerHost.pulseHeader(); openUrl(FORK_URL) } }
    }

    private fun addSearchRows() {
        section(null)
        row("auto-launch delay", { "[${Prefs.autoDelay(this)}ms]" }) {
            CyberDialog.stepSlider(this, title = "auto-launch delay", steps = delaySteps,
                currentValue = Prefs.autoDelay(this),
                onSelect = { ms -> Prefs.setAutoDelay(this, ms); refresh() }
            )
        }
        row("search matching", { if (Prefs.searchFromStart(this)) "[starts with]" else "[contains]" }) {
            Prefs.setSearchFromStart(this, !Prefs.searchFromStart(this)); refresh()
        }
        toggle("keyword replaces app name", { Prefs.keywordReplacesName(this) }) { Prefs.setKeywordReplacesName(this, it) }
        toggle("open keyboard on home", { Prefs.autoKeyboard(this) }) { Prefs.setAutoKeyboard(this, it) }
        row("floating keyboard side (landscape)", { if (Prefs.floatingKeyboardLeft(this)) "[left]" else "[right]" }) {
            Prefs.setFloatingKeyboardLeft(this, !Prefs.floatingKeyboardLeft(this)); refresh()
        }
    }

    private fun addHomeRows() {
        section("home screen")
        toggle("show clock", { Prefs.showClock(this) }) { Prefs.setShowClock(this, it) }
        row("clock format", { if (Prefs.use24hClock(this)) "[24h]" else "[12h]" }) {
            Prefs.setUse24hClock(this, !Prefs.use24hClock(this)); refresh()
        }
        row("clock size", { "[${Prefs.clockSize(this)}]" }) {
            CyberDialog.singleChoice(this, title = "clock size", items = sizes,
                checkedIndex = sizes.indexOf(Prefs.clockSize(this))
            ) { which -> Prefs.setClockSize(this, sizes[which]); refresh() }
        }
        toggle("show date", { Prefs.showDate(this) }) { Prefs.setShowDate(this, it) }
        toggle("show ram", { Prefs.showRam(this) }) { Prefs.setShowRam(this, it) }
        row("show screen time", {
            when {
                !Prefs.showScreenTime(this) -> OFF
                !ScreenTime.hasAccess(this) -> "$ON needs access"
                else -> ON
            }
        }) {
            val enabling = !Prefs.showScreenTime(this)
            Prefs.setShowScreenTime(this, enabling); refresh()
            if (enabling && !ScreenTime.hasAccess(this)) {
                CyberDialog.confirm(this, title = "usage access needed",
                    message = "to show today's screen time, allow cybr-launcher under usage access.\n\nit's read on this device only - nothing is sent anywhere.",
                    positiveText = "open settings", negativeText = "skip",
                    onPositive = { ScreenTime.openAccessSettings(this) }
                )
            }
        }
        row("now playing access", {
            if (MusicNotificationListener.isEnabled(this)) "[on]" else "[needs access]"
        }) {
            CyberDialog.confirm(this, title = "notification access",
                message = "enable notification access for cybr-launcher to read now playing info.\n\nno data is tracked.",
                positiveText = "open settings", negativeText = "cancel",
                onPositive = { SpecialAccess.open(this, Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) }
            )
        }
        toggle("show todo", { Prefs.showTodo(this) }) { Prefs.setShowTodo(this, it) }
        toggle("show favorite labels", { Prefs.showFavoriteLabels(this) }) { Prefs.setShowFavoriteLabels(this, it) }
    }

    private fun addButtonRows() {
        section("buttons")
        toggle("show all apps button", { Prefs.showAllAppsButton(this) }) { Prefs.setShowAllAppsButton(this, it) }
        row("show settings button", { if (Prefs.showSettingsButton(this)) ON else OFF }) { toggleSettingsButton() }

        val styles = arrayOf("both", "icon", "text")
        val styleNames = arrayOf("icon + text", "icon only", "text only")
        row("button style", { "[${styleNames[styles.indexOf(Prefs.navStyle(this)).coerceAtLeast(0)]}]" }) {
            CyberDialog.singleChoice(this, title = "button style", items = styleNames,
                checkedIndex = styles.indexOf(Prefs.navStyle(this))
            ) { which -> Prefs.setNavStyle(this, styles[which]); refresh() }
        }
    }

    /** Hiding the button must leave a way back in, so settings then appears in the app list. */
    private fun toggleSettingsButton() {
        fun apply(show: Boolean) {
            Prefs.setShowSettingsButton(this, show)
            AppRepository.reload(this)
            refresh()
        }
        if (!Prefs.showSettingsButton(this)) { apply(true); return }
        CyberDialog.confirm(this, title = "hide settings button",
            message = "you can still open settings by searching \"cybr-launcher\" or from all apps.",
            positiveText = "hide", negativeText = "cancel",
            onPositive = { apply(false) })
    }

    // --- Font menu: built-in, the stored custom font, Google Fonts download, or a file ---

    private fun showFontMenu() {
        val style = Prefs.fontStyle(this)
        val hasCustom = Prefs.customFontPath(this).isNotEmpty()
        val customLabel = Prefs.customFontName(this).lowercase().ifEmpty { "imported font" }

        val items = mutableListOf("monospace", "clean (sans-serif)", "phone default")
        val actions = mutableListOf({ setBuiltInFont("mono") }, { setBuiltInFont("clean") }, { setBuiltInFont("system") })
        FontManager.BUNDLED.forEach { font ->
            items += font.label
            actions += { setBuiltInFont(font.id) }
        }
        var checked = when (style) {
            "clean" -> 1
            "system" -> 2
            "custom" -> -1
            "mono" -> 0
            else -> FontManager.BUNDLED.indexOfFirst { it.id == style }.let { if (it >= 0) 3 + it else 0 }
        }
        if (hasCustom) {
            if (style == "custom") checked = items.size
            items += customLabel
            actions += { Prefs.setFontStyle(this, "custom"); FontManager.clearCache(); refresh() }
        } else if (checked < 0) {
            checked = 0
        }
        items += "download font…"; actions += { showFontDownloads() }
        items += "import from file…"; actions += { fontPickerLauncher.launch("*/*") }

        // Bold applies to whichever font is chosen; settings behind the dialog update live as a preview
        val bold = CyberDialog.TitleToggle("bold", isOn = { Prefs.fontBold(this) }) {
            Prefs.setFontBold(this, !Prefs.fontBold(this)); FontManager.clearCache(); refresh()
        }
        // Size sits under the title too, so the whole font setting is in one place
        val size = CyberDialog.Segmented("size", sizes, selected = { sizes.indexOf(Prefs.fontSize(this)) }) {
            Prefs.setFontSize(this, sizes[it]); refresh()
        }
        CyberDialog.singleChoice(this, title = "font", items = items.toTypedArray(), checkedIndex = checked,
            toggle = bold, segmented = size) { actions[it]() }
    }

    private fun setBuiltInFont(style: String) {
        Prefs.setFontStyle(this, style); FontManager.clearCache(); refresh()
    }

    private fun showFontDownloads() {
        val fonts = GoogleFonts.MONO + GoogleFonts.SANS
        val current = if (Prefs.fontStyle(this) == "custom") Prefs.customFontName(this) else ""
        CyberDialog.options(this, title = "google fonts", subtitle = "free · open font license",
            items = fonts.map { it.lowercase() }.toTypedArray(),
            icons = IntArray(fonts.size) { if (fonts[it] == current) R.drawable.ic_radio_on else R.drawable.ic_download },
            trailing = Array(fonts.size) { if (it < GoogleFonts.MONO.size) "mono" else "sans" }
        ) { which ->
            val name = fonts[which]
            toast("downloading ${name.lowercase()}…")
            GoogleFonts.download(this, name) { ok ->
                if (isDestroyed) return@download
                if (ok) {
                    Prefs.setFontStyle(this, "custom"); FontManager.clearCache(); refresh()
                    toast("${name.lowercase()} applied")
                } else {
                    toast("couldn't download - needs google play services and internet", error = true)
                }
            }
        }
    }

    private fun openHomeSettings() {
        try { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
        catch (_: Exception) { try { startActivity(Intent(Settings.ACTION_SETTINGS)) } catch (_: Exception) {} }
    }

    private fun isDefaultLauncher(): Boolean {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val ri = packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        return ri?.activityInfo?.packageName == packageName
    }

    /**
     * Draws an icon centred on the middle of lowercase letters. ImageSpan centres on the whole line,
     * ascent to descent, which leaves the icon sitting above text like "set".
     */
    private class CenteredIconSpan(private val icon: Drawable) : ReplacementSpan() {
        override fun getSize(paint: Paint, text: CharSequence?, start: Int, end: Int, fm: Paint.FontMetricsInt?) =
            icon.bounds.width()

        override fun draw(canvas: Canvas, text: CharSequence?, start: Int, end: Int, x: Float,
                          top: Int, y: Int, bottom: Int, paint: Paint) {
            val xHeight = Rect().also { paint.getTextBounds("x", 0, 1, it) }.height()
            canvas.save()
            canvas.translate(x, y - xHeight / 2f - icon.bounds.height() / 2f)
            icon.draw(canvas)
            canvas.restore()
        }
    }

    private fun enableSoundBar() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            Prefs.setShowSoundBar(this, true)
            refresh()
            return
        }
        // Asked only here, when the user turns the sound bar on — never from launcher startup.
        CyberDialog.confirm(
            this,
            title = "microphone access",
            message = "the sound bar measures what's playing so the bars can follow it. audio stays on this device — nothing is recorded or sent.\n\nandroid treats that as microphone access. if you deny it, the sound bar stays off.",
            positiveText = "continue",
            negativeText = "cancel",
            onPositive = { recordAudioPermission.launch(Manifest.permission.RECORD_AUDIO) },
        )
    }

    /** Permission denied: the row stays off, and say why. Offer system settings once asking again won't show a dialog. */
    private fun explainSoundBarDenied() {
        val canAskAgain = shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)
        CyberDialog.confirm(
            this,
            title = "sound bar stays off",
            message = "microphone access was denied, so the sound bar stays off. the bars need it to follow what's playing, and without it they don't run.\n\naudio would only be analysed on this device for the visualizer — nothing is recorded or sent.",
            positiveText = if (canAskAgain) "ok" else "app settings",
            negativeText = if (canAskAgain) null else "ok",
            onPositive = {
                if (!canAskAgain) {
                    try {
                        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                    } catch (_: Exception) {}
                }
            },
        )
    }

    // --- Appearance: chromekit theme, glass and Shadow; background image; sound bar ---

    /** A theme setting changed: repaint this screen (and the launcher, on return) in the new look. */
    private fun glitchLabel(t: com.oni3xe.chromekit.views.GlitchType) = when (t) {
        com.oni3xe.chromekit.views.GlitchType.SCANLINES -> "scanlines"
        com.oni3xe.chromekit.views.GlitchType.RGB_SPLIT -> "rgb split"
        com.oni3xe.chromekit.views.GlitchType.TEAR -> "flicker / tear"
        com.oni3xe.chromekit.views.GlitchType.BLOCKS -> "noise blocks"
    }

    private fun themeChanged() {
        Palette.clearCache()
        Wallpaper.prepare(this)
        recreate()
    }

    /** App list, icon and font appearance (moved here from the main menu). */
    private fun addIconAndFontRows() {
        section("app icons")
        // All apps view and font open a dialog rather than a page
        row("all apps view", {
            when {
                Prefs.allAppsGrid(this) -> "[grid · ${Prefs.allAppsColumns(this)} columns]"
                !Prefs.showAppIcons(this) -> "[list - without icons]"
                else -> "[list]"
            }
        }) {
            CyberDialog.gridPicker(this, title = "all apps view", isGrid = Prefs.allAppsGrid(this),
                icons = Prefs.showAppIcons(this), columns = Prefs.allAppsColumns(this),
                min = Prefs.MIN_GRID_COLUMNS, max = Prefs.MAX_GRID_COLUMNS
            ) { grid, icons, columns ->
                Prefs.setAllAppsGrid(this, grid); Prefs.setShowAppIcons(this, icons)
                Prefs.setAllAppsColumns(this, columns); refresh()
            }
        }
        row("icon color", {
            when (val mode = Prefs.iconColorMode(this)) {
                IconStyle.COLOR_TINT -> "[tint · ${Prefs.iconTintHex(this)?.lowercase() ?: "theme"}]"
                else -> "[${IconStyle.colorLabel(mode)}]"
            }
        }) {
            val modes = arrayOf(IconStyle.COLOR_GRAYSCALE, IconStyle.COLOR_ORIGINAL, IconStyle.COLOR_TINT)
            val labels = arrayOf("grayscale", "original colours", "tint to a colour")
            val checked = modes.indexOf(Prefs.iconColorMode(this)).coerceAtLeast(0)
            CyberDialog.singleChoice(this, title = "icon color", items = labels, checkedIndex = checked) { which ->
                val mode = modes[which]
                if (mode == IconStyle.COLOR_TINT) {
                    CyberDialog.colorInput(this, "icon tint", Palette.formatHex(Prefs.iconTint(this)), Palette.formatHex(ThemeColor.RED)) { hex ->
                        Prefs.setIconTintHex(this, hex)
                        Prefs.setIconColorMode(this, IconStyle.COLOR_TINT)
                        refresh()
                    }
                } else {
                    Prefs.setIconColorMode(this, mode)
                    refresh()
                }
            }
        }
        row("icon shape", { "[${IconStyle.shapeLabel(Prefs.iconShape(this))}]" }) {
            val shapes = IconStyle.SHAPES.toTypedArray()
            val labels = shapes.map { IconStyle.shapeLabel(it) }.toTypedArray()
            val checked = shapes.indexOf(Prefs.iconShape(this)).coerceAtLeast(0)
            CyberDialog.singleChoice(this, title = "icon shape", items = labels, checkedIndex = checked) { which ->
                Prefs.setIconShape(this, shapes[which]); refresh()
            }
        }
        toggle("icon frame", { Prefs.iconFrameEnabled(this) }) { Prefs.setIconFrameEnabled(this, it); refresh() }
        row("icon frame color", { "[${Prefs.iconFrameHex(this)?.lowercase() ?: "theme"}]" }) {
            CyberDialog.colorInput(this, "icon frame", Palette.formatHex(Prefs.iconFrame(this)), Palette.formatHex(ThemeColor.RED)) { hex ->
                Prefs.setIconFrameHex(this, hex)
                Prefs.setIconFrameEnabled(this, true)
                refresh()
            }
        }
        row("reset icon style", { if (Prefs.iconStyleIsDefault(this)) "[default]" else "→" }) {
            if (Prefs.iconStyleIsDefault(this)) return@row
            CyberDialog.confirm(
                this,
                title = "reset icon style",
                message = "restore the theme colour for the tint and the icon frame, and square icons?",
                positiveText = "reset",
                negativeText = "cancel",
                onPositive = { Prefs.resetIconStyle(this); refresh() },
            )
        }
        toggle("a-z scrubber in all apps", { Prefs.showAlphabetScrubber(this) }) { Prefs.setShowAlphabetScrubber(this, it) }
        section("font")
        val fontRow = row("font", {
            val name = when (val style = Prefs.fontStyle(this)) {
                "custom" -> Prefs.customFontName(this).lowercase().ifEmpty { "custom" }
                else -> FontManager.styleLabel(style)
            }
            val size = Prefs.fontSize(this).takeIf { it != "default" }
            "[" + listOfNotNull(name, "bold".takeIf { Prefs.fontBold(this) }, size).joinToString(" · ") + "]"
        }) { showFontMenu() }
        // The only place Settings previews the chosen font: its own value
        updaters += {
            fontRow.findViewById<TextView>(R.id.rowState).apply {
                typeface = FontManager.getTypeface(this@SettingsActivity)
                textSize = Tokens.Type.DATA_SP * FontManager.sizeMultiplier(this@SettingsActivity)
            }
        }
        row("reset font", { if (Prefs.fontIsDefault(this)) "[default]" else "→" }) {
            if (Prefs.fontIsDefault(this)) return@row
            CyberDialog.confirm(
                this,
                title = "reset font",
                message = "restore rajdhani semibold, large size, and bold off?",
                positiveText = "reset",
                negativeText = "cancel",
                onPositive = {
                    Prefs.resetFont(this)
                    FontManager.clearCache()
                    refresh()
                },
            )
        }
    }

    /** below apps (the original place), below search bar (one frame with it), popup (from the music button). */
    private fun mediaPositionLabel(v: String) = when (v) {
        Prefs.MEDIA_BELOW_SEARCH -> "below search bar"
        Prefs.MEDIA_POPUP -> "popup"
        else -> "below apps"
    }

    private fun addAppearanceRows() {
        section("theme")
        toggle("glass", { Prefs.themeGlass(this) }) { Prefs.setThemeGlass(this, it); themeChanged() }
        row("theme", { "[${ActiveTheme.theme.label}]" }) {
            val themes = LauncherThemes.all
            CyberDialog.singleChoice(
                this, title = "theme", items = themes.map { it.label }.toTypedArray(),
                checkedIndex = themes.indexOfFirst { it.id == Prefs.themeId(this) }.coerceAtLeast(0),
            ) { which ->
                if (themes[which].id != Prefs.themeId(this)) { Prefs.setThemeId(this, themes[which].id); themeChanged() }
            }
        }
        // Button chrome for this launcher and the other cybr apps. Unstored default is segmented / regular.
        row("button style", { "[${Prefs.buttonStyle(this).id}]" }) {
            val styles = com.oni3xe.chromekit.theme.ButtonStyle.entries
            CyberDialog.singleChoice(
                this, title = "button style", items = styles.map { it.id }.toTypedArray(),
                checkedIndex = styles.indexOf(Prefs.buttonStyle(this)).coerceAtLeast(0),
            ) { which ->
                if (styles[which] != Prefs.buttonStyle(this)) { Prefs.setButtonStyle(this, styles[which]); themeChanged() }
            }
        }
        row("button size", { "[${Prefs.buttonSize(this).id}]" }) {
            val buttonSizes = com.oni3xe.chromekit.theme.ButtonSize.entries
            CyberDialog.singleChoice(
                this, title = "button size", items = buttonSizes.map { it.id }.toTypedArray(),
                checkedIndex = buttonSizes.indexOf(Prefs.buttonSize(this)).coerceAtLeast(0),
            ) { which ->
                if (buttonSizes[which] != Prefs.buttonSize(this)) { Prefs.setButtonSize(this, buttonSizes[which]); themeChanged() }
            }
        }
        // Glass blur style (used with glass on): plain = the blur alone; glass = blur + bloom,
        // a slight saturation/tone boost, a light band on panel edges and fine grain (default)
        row("blur style", { "[${Prefs.blurStyle(this).value}]" }) {
            val styles = com.oni3xe.chromekit.views.BlurStyle.entries
            CyberDialog.singleChoice(
                this, title = "blur style", items = styles.map { it.value }.toTypedArray(),
                checkedIndex = styles.indexOf(Prefs.blurStyle(this)).coerceAtLeast(0),
            ) { which ->
                if (styles[which] != Prefs.blurStyle(this)) { Prefs.setBlurStyle(this, styles[which]); themeChanged() }
            }
        }
        toggle("shadow", { Prefs.themeShadow(this) }) { Prefs.setThemeShadow(this, it); themeChanged() }
        // Glitch overlay: short, subtle bursts on home; off with reduced motion
        // Reduced motion (system animator duration scale 0: developer option or "remove animations")
        // turns it off by design; the row says so
        toggle(if (com.oni3xe.chromekit.views.GlitchMath.reduceMotion(this)) "glitch effect (off: animations are off)" else "glitch effect",
            { Prefs.glitchOn(this) }) { Prefs.setGlitchOn(this, it); applyGlitchPreview(burst = true) }
        row("glitch type", { "[${glitchLabel(Prefs.glitchType(this))}]" }) {
            val types = com.oni3xe.chromekit.views.GlitchType.entries
            CyberDialog.singleChoice(
                this, title = "glitch type", items = types.map { glitchLabel(it) }.toTypedArray(),
                checkedIndex = types.indexOf(Prefs.glitchType(this)).coerceAtLeast(0),
            ) { which -> Prefs.setGlitchType(this, types[which]); refresh(); applyGlitchPreview(burst = true) }
        }
        row("glitch strength", { "[${Prefs.glitchStrength(this)}]" }) {
            CyberDialog.intSlider(
                this, title = "glitch strength",
                min = com.oni3xe.chromekit.views.GlitchMath.MIN_STRENGTH, max = com.oni3xe.chromekit.views.GlitchMath.MAX_STRENGTH,
                current = Prefs.glitchStrength(this), suffix = "",
                onChange = { v -> Prefs.setGlitchStrength(this, v) },
                onDone = { refresh(); applyGlitchPreview(burst = true) },
            )
        }
        // How often bursts come (separate from strength): 1 = rare (the original), 3 = frequent
        row("glitch frequency", { "[${Prefs.glitchFrequency(this)}]" }) {
            CyberDialog.intSlider(
                this, title = "glitch frequency",
                min = com.oni3xe.chromekit.views.GlitchMath.MIN_FREQUENCY, max = com.oni3xe.chromekit.views.GlitchMath.MAX_FREQUENCY,
                current = Prefs.glitchFrequency(this), suffix = "",
                onChange = { v -> Prefs.setGlitchFrequency(this, v) },
                onDone = { refresh(); applyGlitchPreview(burst = true) },
            )
        }
        toggle("tint with theme colour", { Prefs.glitchTint(this) }) { Prefs.setGlitchTint(this, it); applyGlitchPreview(burst = true) }
        toggle("apply this theme to other cybr apps", { Prefs.themeShare(this) }) { Prefs.setThemeShare(this, it) }
        section("background image")
        row("background image", { "[${Wallpaper.modeLabel(this)}]" }) {
            // none = pure black, theme colour = the theme's dark tint, default wallpaper = the
            // theme's bundled image, import = a photo of your own
            CyberDialog.singleChoice(
                this,
                title = "background image",
                items = arrayOf("none", "theme colour", "default wallpaper", "import…"),
                checkedIndex = when (Prefs.wallpaperMode(this)) {
                    Wallpaper.MODE_NONE -> 0
                    Wallpaper.MODE_THEME -> 1
                    Wallpaper.MODE_CUSTOM -> if (Wallpaper.customFile(this).exists()) 3 else 2
                    else -> 2
                },
            ) { which ->
                when (which) {
                    0 -> { Wallpaper.remove(this, Wallpaper.MODE_NONE); refresh() }
                    1 -> { Wallpaper.remove(this, Wallpaper.MODE_THEME); refresh() }
                    2 -> {
                        Prefs.setWallpaperMode(this, Wallpaper.MODE_DEFAULT)
                        Wallpaper.prepare(this)
                        refresh()
                    }
                    3 -> wallpaperPicker.launch("image/*")
                }
            }
        }
        row("image opacity", { "[${Prefs.wallpaperOpacity(this)}%]" }) {
            CyberDialog.percentSlider(
                this, "image opacity", Prefs.wallpaperOpacity(this),
                onChange = { v ->
                    Prefs.setWallpaperOpacity(this, v)
                    Wallpaper.invalidate()
                },
                onDone = { refresh() },
            )
        }
        row("image blur", { "[${Prefs.wallpaperBlur(this)}%]" }) {
            CyberDialog.percentSlider(
                this, "image blur", Prefs.wallpaperBlur(this),
                onChange = { v ->
                    Prefs.setWallpaperBlur(this, v)
                    Wallpaper.rebuild(this)
                },
                onDone = { refresh() },
            )
        }
        addIconAndFontRows()
        section("media controls")
        row("media controls position", { "[${mediaPositionLabel(Prefs.mediaPosition(this))}]" }) {
            val positions = Prefs.MEDIA_POSITIONS
            CyberDialog.singleChoice(
                this, title = "media controls position",
                items = positions.map { mediaPositionLabel(it) }.toTypedArray(),
                checkedIndex = positions.indexOf(Prefs.mediaPosition(this)).coerceAtLeast(0),
            ) { which -> Prefs.setMediaPosition(this, positions[which]); refresh() }
        }
        section("sound bar")
        row("show sound bar", { if (Prefs.showSoundBar(this)) ON else OFF }) {
            if (Prefs.showSoundBar(this)) {
                Prefs.setShowSoundBar(this, false)
                refresh()
            } else {
                enableSoundBar()
            }
        }
        row("sound bar color", { "[${Prefs.soundBarColorHex(this)?.lowercase() ?: "theme"}]" }) {
            CyberDialog.colorInput(
                this,
                "sound bar color",
                Palette.formatHex(Prefs.soundBarColor(this)),
                Palette.formatHex(ThemeColor.RED),
            ) { hex -> Prefs.setSoundBarColor(this, hex); refresh() }
        }
        row("sound bar height", { "[${Prefs.soundBarHeight(this)}dp]" }) {
            CyberDialog.intSlider(
                this,
                title = "sound bar height",
                min = Prefs.MIN_SOUND_BAR_HEIGHT,
                max = Prefs.MAX_SOUND_BAR_HEIGHT,
                current = Prefs.soundBarHeight(this),
                suffix = "dp",
                onChange = { v -> Prefs.setSoundBarHeight(this, v) },
                onDone = { refresh() },
            )
        }
        section(null)
        row("reset to default", {
            if (Prefs.wallpaperIsDefault(this) && Prefs.soundBarAppearanceIsDefault(this)) "[default]" else "→"
        }) {
            if (Prefs.wallpaperIsDefault(this) && Prefs.soundBarAppearanceIsDefault(this)) return@row
            CyberDialog.confirm(
                this,
                title = "reset appearance",
                message = "restore the theme wallpaper (${Wallpaper.DEFAULT_OPACITY}% opacity, ${Wallpaper.DEFAULT_BLUR}% blur) and the sound bar in the theme colour at ${Prefs.DEFAULT_SOUND_BAR_HEIGHT}dp? the theme, glass and shadow stay as they are.",
                positiveText = "reset",
                negativeText = "cancel",
                onPositive = {
                    Wallpaper.reset(this)
                    Prefs.resetSoundBarAppearance(this)
                    refresh()
                },
            )
        }
    }

    companion object {
        /** Toggle values, display only (the stored booleans are unchanged). */
        private const val ON = "[x]"
        private const val OFF = "[ ]"
        private const val REPO_URL = "https://github.com/DHIRAJ-J-S/MinimalSF_Launcher"
        private const val FORK_URL = "https://github.com/Oni3xe/cybr-launcher"
        private const val EXTRA_PAGE = "page"
        // Each page's title, and its row on the main menu
        private const val PAGE_SEARCH = "search & keyboard"
        private const val PAGE_HOME = "home screen"
        private const val PAGE_APPEARANCE = "appearance"

        internal fun openUrl(activity: android.app.Activity, url: String) {
            try { activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            catch (_: Exception) { HudToast.show(activity, "no browser found", error = true, above = activity.findViewById(R.id.settingsBar) ?: activity.findViewById(R.id.gesturesBar)) }
        }
    }
}
