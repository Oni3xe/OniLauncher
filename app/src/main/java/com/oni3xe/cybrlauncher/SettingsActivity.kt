package com.oni3xe.cybrlauncher

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.style.ReplacementSpan
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.oni3xe.cybrlauncher.cybrcore.HudAction
import com.oni3xe.cybrlauncher.cybrcore.HudActionBar
import com.oni3xe.cybrlauncher.cybrcore.HudPress
import com.oni3xe.cybrlauncher.cybrcore.Tokens

class SettingsActivity : AppCompatActivity() {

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
            Toast.makeText(this, "font imported", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "not a valid font file (.ttf / .otf)", Toast.LENGTH_SHORT).show()
        }
    }

    private val wallpaperPicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@registerForActivityResult
        Wallpaper.import(this, uri) { ok ->
            if (ok) {
                refresh()
                Toast.makeText(this, "background image set", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "couldn't load that image", Toast.LENGTH_SHORT).show()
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

        rows = findViewById(R.id.settingsRows)
        val dp = resources.displayMetrics.density
        screenFrame.chamferPx = Tokens.Shape.CHAMFER_DP * dp
        screenFrame.strokePx = Tokens.Shape.BORDER_DP * dp
        screenFrame.borderColor = Tokens.Role.BORDER
        findViewById<View>(R.id.settingsScreen).apply {
            background = screenFrame
            val b = (Tokens.Shape.BORDER_DP * dp).toInt().coerceAtLeast(1)
            setPadding(b, b, b, b)
        }

        // Settings can be opened before the launcher loaded apps (e.g. process restart)
        AppRepository.init(this)

        val page = intent.getStringExtra(EXTRA_PAGE)
        findViewById<TextView>(R.id.settingsStatus).text = page?.uppercase() ?: ""
        setUpBar(page)
        when (page) {
            PAGE_SEARCH -> addSearchRows()
            PAGE_HOME -> { addHomeRows(); addButtonRows() }
            PAGE_APPEARANCE -> addAppearanceRows()
            else -> addMainRows()
        }
    }

    override fun onResume() {
        super.onResume()
        // Permissions / default launcher may have changed while we were in system settings
        refresh()
    }

    private fun refresh() {
        updaters.forEach { it() }
        // cybrcore 1.1: Settings chrome is tokens only (never the user palette, so never white);
        // the window keeps the background image / colour, and the screen fills surface.1 without one.
        Palette.applyWindow(this)
        screenFrame.fillColor = if (Wallpaper.isVisible(this)) android.graphics.Color.TRANSPARENT else Tokens.Color.SURFACE_1
    }

    /** One action bar row: [ BACK ] [ ... ]. The menu jumps to the other pages and the source links. */
    private fun setUpBar(page: String?) {
        fun open(p: String) = HudAction(p) {
            startActivity(Intent(this, SettingsActivity::class.java).putExtra(EXTRA_PAGE, p))
        }
        val menu = listOf(PAGE_SEARCH, PAGE_HOME, PAGE_APPEARANCE).filter { it != page }.map { open(it) } +
            HudAction("gestures") { startActivity(Intent(this, GesturesActivity::class.java)) } +
            HudAction("minimalsf source") { openUrl(REPO_URL) } +
            HudAction("cybr-launcher source") { openUrl(FORK_URL) }
        findViewById<HudActionBar>(R.id.settingsBar).setActions(listOf(HudAction("back") { finish() }), menu)
    }

    private fun openUrl(url: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        catch (_: Exception) { Toast.makeText(this, "no browser found", Toast.LENGTH_SHORT).show() }
    }

    /** Starts a new chamfered panel, with a section label above it when [title] is given. */
    private fun section(title: String?): LinearLayout {
        val dp = resources.displayMetrics.density
        if (title != null) rows.addView(TextView(this).apply {
            text = title.uppercase()
            setTextColor(Tokens.Color.TEXT_MUTED)
            textSize = Tokens.Type.CAPTION_SP
            letterSpacing = Tokens.Type.SECTION_TRACKING_SP / Tokens.Type.CAPTION_SP
            try { typeface = resources.getFont(R.font.rajdhani_semibold) } catch (_: Exception) {}
            setPadding(0, (Tokens.Space.S16 * dp).toInt(), 0, (Tokens.Space.S8 * dp).toInt())
        })
        val p = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        framePanel(p)
        rows.addView(p, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            if (title == null) topMargin = (Tokens.Space.S12 * dp).toInt()
        })
        panel = p
        return p
    }

    /** cybrcore panel: scrim fill, 1dp red.dim frame, 6dp top-start chamfer (rows start below the cut). */
    private fun framePanel(v: View) {
        ChamferedFrame.attach(v, Tokens.Shape.CHAMFER_DP, 0f, Tokens.Role.BORDER, fill = Tokens.Color.SCRIM, contentPadDp = Tokens.Shape.BORDER_DP)
        val b = (Tokens.Shape.BORDER_DP * resources.displayMetrics.density).toInt().coerceAtLeast(1)
        v.setPadding(b, (Tokens.Shape.CHAMFER_DP * resources.displayMetrics.density).toInt(), b, b)
    }

    private fun addRow(v: View) {
        val p = panel ?: section(null)
        if (p.childCount > 0) p.addView(divider())
        p.addView(v)
    }

    /** Value colours: toggles read [x] in cyan or [ ] in red.dim; links (→) are red; values cyan. */
    private fun paintState(stateView: TextView) {
        val t = stateView.text.toString()
        stateView.setTextColor(when {
            t.startsWith(OFF) -> Tokens.Color.RED_DIM
            t == "→" -> Tokens.Role.COMMAND
            else -> Tokens.Role.READOUT
        })
    }

    // --- Rows ---

    private fun row(label: String, state: () -> String, onClick: () -> Unit): View {
        val v = LayoutInflater.from(this).inflate(R.layout.item_hud_row, rows, false)
        val stateView = v.findViewById<TextView>(R.id.rowState)
        stateView.maxWidth = (resources.displayMetrics.widthPixels * 0.45f).toInt()
        v.findViewById<TextView>(R.id.rowLabel).text = label
        updaters += { stateView.text = state(); paintState(stateView) }
        v.setOnClickListener { onClick() }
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
        d.setTint(stateView.currentTextColor)
        // No space after it: the icon's own padding already spaces it like the "[" before it
        val value = stateView.text.toString().removePrefix("[")
        stateView.text = SpannableStringBuilder("[").append(" ", CenteredIconSpan(d), 0).append(value)
    }

    private fun divider() = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (resources.displayMetrics.density).toInt().coerceAtLeast(1)).apply {
            val m = (Tokens.Space.GUTTER * resources.displayMetrics.density).toInt(); marginStart = m; marginEnd = m
        }
        setBackgroundColor(Tokens.Role.DIVIDER)
    }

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
                IconStyle.COLOR_TINT -> "[tint · ${Prefs.iconTintHex(this).lowercase()}]"
                else -> "[${IconStyle.colorLabel(mode)}]"
            }
        }) {
            val modes = arrayOf(IconStyle.COLOR_GRAYSCALE, IconStyle.COLOR_ORIGINAL, IconStyle.COLOR_TINT)
            val labels = arrayOf("grayscale", "original colours", "tint to a colour")
            val checked = modes.indexOf(Prefs.iconColorMode(this)).coerceAtLeast(0)
            CyberDialog.singleChoice(this, title = "icon color", items = labels, checkedIndex = checked) { which ->
                val mode = modes[which]
                if (mode == IconStyle.COLOR_TINT) {
                    CyberDialog.colorInput(this, "icon tint", Prefs.iconTintHex(this), IconStyle.DEFAULT_TINT) { hex ->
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
            val shapes = arrayOf(
                IconStyle.SHAPE_ORIGINAL, IconStyle.SHAPE_CIRCLE, IconStyle.SHAPE_SQUIRCLE,
                IconStyle.SHAPE_ROUNDED, IconStyle.SHAPE_SQUARE,
            )
            val labels = arrayOf("original", "circle", "squircle", "rounded square", "square")
            val checked = shapes.indexOf(Prefs.iconShape(this)).coerceAtLeast(0)
            CyberDialog.singleChoice(this, title = "icon shape", items = labels, checkedIndex = checked) { which ->
                Prefs.setIconShape(this, shapes[which]); refresh()
            }
        }
        toggle("icon frame", { Prefs.iconFrameEnabled(this) }) { Prefs.setIconFrameEnabled(this, it); refresh() }
        row("icon frame color", { "[${Prefs.iconFrameHex(this).lowercase()}]" }) {
            CyberDialog.colorInput(this, "icon frame", Prefs.iconFrameHex(this), IconStyle.DEFAULT_FRAME) { hex ->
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
                message = "restore tint ${IconStyle.DEFAULT_TINT.lowercase()}, square icons, and the ${IconStyle.DEFAULT_FRAME.lowercase()} icon frame?",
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
        section("more")
        pageRow(PAGE_APPEARANCE)
        row("gestures", { "→" }) { startActivity(Intent(this, GesturesActivity::class.java)) }

        findViewById<View>(R.id.creditsGroup).apply {
            visibility = View.VISIBLE
            framePanel(this)
            (layoutParams as? LinearLayout.LayoutParams)?.topMargin = (Tokens.Space.S24 * resources.displayMetrics.density).toInt()
        }
        findViewById<TextView>(R.id.versionText).text = getString(R.string.app_name) + " v" + try {
            packageManager.getPackageInfo(packageName, 0).versionName
        } catch (_: PackageManager.NameNotFoundException) { "?" }
        findViewById<View>(R.id.githubBtn).apply { HudPress.row(this); setOnClickListener { openUrl(REPO_URL) } }
        findViewById<View>(R.id.cybrlauncherGithubBtn).apply { HudPress.row(this); setOnClickListener { openUrl(FORK_URL) } }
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
        row("search bar position", { if (Prefs.searchAtBottom(this)) "[bottom]" else "[top]" }) {
            Prefs.setSearchAtBottom(this, !Prefs.searchAtBottom(this)); refresh()
        }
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
            Toast.makeText(this, "downloading ${name.lowercase()}…", Toast.LENGTH_SHORT).show()
            GoogleFonts.download(this, name) { ok ->
                if (isDestroyed) return@download
                if (ok) {
                    Prefs.setFontStyle(this, "custom"); FontManager.clearCache(); refresh()
                    Toast.makeText(this, "${name.lowercase()} applied", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "couldn't download - needs google play services and internet", Toast.LENGTH_LONG).show()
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

    // --- Appearance: palette colours, typed as hex ---

    private fun addAppearanceRows() {
        section("colours")
        Palette.SLOTS.forEach { colorRow(it) }
        section("background image")
        row("background image", { "[${Wallpaper.modeLabel(this)}]" }) {
            CyberDialog.options(
                this,
                title = "background image",
                items = arrayOf("default wallpaper", "choose photo…", "none"),
            ) { which ->
                when (which) {
                    0 -> {
                        Prefs.setWallpaperMode(this, Wallpaper.MODE_DEFAULT)
                        Wallpaper.prepare(this)
                        refresh()
                    }
                    1 -> wallpaperPicker.launch("image/*")
                    2 -> {
                        Wallpaper.remove(this)
                        refresh()
                    }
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
        row("image noise", { "[${Prefs.wallpaperNoise(this)}%]" }) {
            CyberDialog.percentSlider(
                this, "image noise", Prefs.wallpaperNoise(this),
                onChange = { v ->
                    Prefs.setWallpaperNoise(this, v)
                    Wallpaper.rebuild(this)
                },
                onDone = { refresh() },
            )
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
        row("sound bar color", { "[${Prefs.soundBarColorHex(this).lowercase()}]" }) {
            CyberDialog.colorInput(
                this,
                "sound bar color",
                Prefs.soundBarColorHex(this),
                Prefs.DEFAULT_SOUND_BAR_COLOR,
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
            if (Prefs.colorsAreDefault(this) && Prefs.wallpaperIsDefault(this) && Prefs.soundBarAppearanceIsDefault(this)) "[default]" else "→"
        }) {
            if (Prefs.colorsAreDefault(this) && Prefs.wallpaperIsDefault(this) && Prefs.soundBarAppearanceIsDefault(this)) return@row
            CyberDialog.confirm(
                this,
                title = "reset appearance",
                message = "restore the default colours (black background, ${Palette.HEX_FOREGROUND.lowercase()} app list, ${Palette.HEX_TASK.lowercase()} tasks, ${Palette.HEX_BORDER.lowercase()} border, ${Palette.HEX_MUTED.lowercase()} muted, options and completed tasks), the default background image (100% opacity, 10% blur, 8% noise), and the sound bar colour ${Prefs.DEFAULT_SOUND_BAR_COLOR.lowercase()} at 48dp?",
                positiveText = "reset",
                negativeText = "cancel",
                onPositive = {
                    Prefs.resetColors(this)
                    Wallpaper.reset(this)
                    Prefs.resetSoundBarAppearance(this)
                    refresh()
                },
            )
        }
    }

    private fun colorRow(slot: String) {
        val v = LayoutInflater.from(this).inflate(R.layout.item_hud_row, rows, false) as LinearLayout
        val stateView = v.findViewById<TextView>(R.id.rowState)
        v.findViewById<TextView>(R.id.rowLabel).text = Palette.slotLabel(slot)
        val swatch = View(this).apply {
            val s = (16 * resources.displayMetrics.density).toInt()
            layoutParams = LinearLayout.LayoutParams(s, s).apply {
                marginEnd = (12 * resources.displayMetrics.density).toInt()
            }
            setTag(R.id.tag_color_skip, true)
        }
        // Label, swatch, then the hex value on the right
        v.addView(swatch, 1)
        updaters += {
            val color = Prefs.color(this, slot)
            stateView.text = Prefs.colorHex(this, slot).lowercase()
            swatch.background = GradientDrawable().apply {
                setColor(color)
                setStroke((resources.displayMetrics.density).toInt().coerceAtLeast(1), Tokens.Role.BORDER)
            }
        }
        HudPress.row(v)
        v.setOnClickListener {
            CyberDialog.colorInput(
                this,
                Palette.slotLabel(slot),
                Prefs.colorHex(this, slot),
                Palette.defaultHex(slot)
            ) { hex -> Prefs.setColor(this, slot, hex); refresh() }
        }
        addRow(v)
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
    }
}
