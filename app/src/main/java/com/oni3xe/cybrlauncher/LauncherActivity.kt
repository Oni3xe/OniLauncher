package com.oni3xe.cybrlauncher

import android.graphics.Color
import com.oni3xe.cybrlauncher.chromekit.theme.LauncherThemes
import com.oni3xe.cybrlauncher.chromekit.theme.ActiveTheme
import com.oni3xe.cybrlauncher.chromekit.theme.ThemeColor
import com.oni3xe.cybrlauncher.chromekit.ButtonChrome
import com.oni3xe.cybrlauncher.chromekit.HudButtonRow
import com.oni3xe.cybrlauncher.chromekit.HudPress
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import android.provider.Settings
import android.text.Editable
import android.text.TextPaint
import android.text.TextWatcher
import android.util.TypedValue
import android.view.GestureDetector
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.ui.platform.ComposeView
import androidx.core.widget.TextViewCompat
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsAnimationCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.max

class LauncherActivity : AppCompatActivity(), GestureActions.Host {

    private enum class Results { IDLE, LIST, NO_MATCH, AUTO }

    private lateinit var rootLayout: LinearLayout
    private lateinit var clockText: ComposeView
    private lateinit var ramText: TextView
    private lateinit var dateText: TextView
    private lateinit var searchInput: EditText
    /** The search bar's frame; holds the media panel with media controls "below search bar". */
    private lateinit var searchPanel: LinearLayout
    private lateinit var searchMediaDivider: View
    /** Media controls "popup": the open popup holding [mediaPanel], or null. */
    private var mediaPopup: android.app.Dialog? = null
    private lateinit var clearBtn: View
    private lateinit var screenTimeText: TextView
    private lateinit var searchTopSlot: FrameLayout
    private lateinit var favoritesBox: LinearLayout
    private lateinit var favoritesRow: LinearLayout
    private lateinit var homeDock: LinearLayout
    private lateinit var mediaToggle: TextView
    private lateinit var mediaPanel: LinearLayout
    private lateinit var mediaDivider: View
    private lateinit var mediaControls: View
    private lateinit var mediaPrev: ImageView
    private lateinit var mediaPlay: ImageView
    private lateinit var mediaNext: ImageView
    private lateinit var appList: RecyclerView
    private lateinit var noMatch: TextView
    private lateinit var autoLaunchBar: LinearLayout
    private lateinit var autoLaunchIcon: ImageView
    private lateinit var autoLaunchName: TextView
    private lateinit var soundBar: SoundBarView
    private lateinit var musicTitle: TextView
    private lateinit var homeTipView: TextView
    private lateinit var allAppsBtn: TextView
    private lateinit var settingsBtn: TextView
    private lateinit var headerGroup: LinearLayout
    private lateinit var resultsGroup: LinearLayout
    private lateinit var footerGroup: LinearLayout
    private lateinit var navGroup: HudButtonRow

    // Landscape: two panes, and the keyboard is either docked (takes height) or floating (covers a side)
    private var landscape = false
    // Landscape's left pane (clock, music, todo) and the line beside it
    private var infoPane: View? = null
    private var paneDivider: View? = null
    private var dockedIme = false
    private var floatingIme = false
    /** A keyboard is up (docked; a floating one leaves the bottom free): the todo + bottom bar hide. */
    private var imeUp = false
    private lateinit var todoTab: ImageView
    private lateinit var addTaskRow: View

    private lateinit var todoList: MaxHeightRecyclerView
    private lateinit var todoDivider: View
    private lateinit var todoSection: View
    private lateinit var todoCount: TextView
    private lateinit var todoUndo: TextView
    private lateinit var appListFrame: View
    private lateinit var scrubber: AlphabetScrubber
    private var todos = mutableListOf<TodoItem>()
    private lateinit var todoAdapter: InlineTodoAdapter

    private lateinit var adapter: AppAdapter
    private val handler = Handler(Looper.getMainLooper())
    private var autoLaunchRunnable: Runnable? = null
    private var showingAllApps = false
    private var keepAllAppsOpen = false
    private var launchCooldown = false
    private var results = Results.IDLE
    private var bestMatch: AppInfo? = null

    // Set when any setting changes; UI is re-applied on next resume instead of every resume
    private var uiDirty = true
    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> uiDirty = true }
    // App list changes while stopped are applied on the next start (no view work in the background)
    private val appsListener: () -> Unit = { if (started) onAppsChanged() else appsDirty = true }
    /** Between onStart and onStop. While stopped the launcher does no background work at all. */
    private var started = false
    private var appsDirty = false

    // Media - event driven via session listener + controller callback (no polling)
    private var sessionsListener: MediaSessionManager.OnActiveSessionsChangedListener? = null
    private var activeController: MediaController? = null
    private var musicNeedsAccess = false
    private val mediaCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = displayMeta(metadata)
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            updatePlayIcon(state)
            updateSoundBar()
        }
        override fun onSessionDestroyed() = bindController(null)
    }

    // Pull-down
    private var pullStartX = 0f
    private var pullStartY = 0f
    private var swipeDown = false
    private var swipeUp = false
    private var swipeLeft = false
    private var swipeRight = false
    private var pullTriggered = false
    private val pullThreshold by lazy { dp(48f) }
    private val hitRect = Rect()

    // IME-synced insets
    private var imeAnimating = false
    private var navBottom = 0

    private var clockFormat: SimpleDateFormat? = null
    private var clockIs24h = false
    private var dateFormat = SimpleDateFormat("EEEE, MMM d", Locale.getDefault())

    // Aligned to the minute boundary so the clock never lags up to 30s behind
    private val clockRunnable = object : Runnable {
        override fun run() {
            updateClock()
            // Also runs once on every resume, since onResume posts this immediately
            refreshScreenTime()
            handler.postDelayed(this, 60_000 - System.currentTimeMillis() % 60_000 + 20)
        }
    }

    // A 2s refresh is plenty for a glance; only runs while the RAM text is shown
    private val ramRunnable = object : Runnable {
        override fun run() { updateRam(); handler.postDelayed(this, 2_000) }
    }

    private lateinit var homeGestureDetector: GestureDetector
    // The gesture that ran last, so prompts can name it ("to lock the screen with swipe down...")
    private var lastGesture = Prefs.Gesture.DOUBLE_TAP

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Palette.applyWindow(this)
        setContentView(R.layout.activity_launcher)
        HeaderDividerHost.bindClock(findViewById(R.id.clockText))
        // Glitch overlay on top of everything (Appearance; off by default). Idle between bursts.
        glitchOverlay = com.oni3xe.chromekit.views.GlitchOverlayView(this)
        addContentView(glitchOverlay, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        rootLayout = findViewById(R.id.rootLayout)
        clockText = findViewById(R.id.clockText)
        ramText = findViewById(R.id.ramText)
        dateText = findViewById(R.id.dateText)
        searchTopSlot = findViewById(R.id.searchTopSlot)
        favoritesBox = findViewById(R.id.favoritesBox)
        favoritesRow = findViewById(R.id.favoritesRow)
        homeDock = findViewById(R.id.homeDock)
        mediaToggle = findViewById(R.id.mediaToggle)
        mediaPanel = findViewById(R.id.mediaPanel)
        mediaDivider = findViewById(R.id.mediaDivider)
        mediaControls = findViewById(R.id.mediaControls)
        mediaPrev = findViewById(R.id.mediaPrev)
        mediaPlay = findViewById(R.id.mediaPlay)
        mediaNext = findViewById(R.id.mediaNext)
        searchInput = findViewById(R.id.searchInput)
        searchPanel = findViewById(R.id.searchPanel)
        searchMediaDivider = findViewById(R.id.searchMediaDivider)
        clearBtn = findViewById(R.id.clearBtn)
        screenTimeText = findViewById(R.id.screenTimeText)
        appList = findViewById(R.id.appList)
        noMatch = findViewById(R.id.noMatch)
        autoLaunchBar = findViewById(R.id.autoLaunchBar)
        autoLaunchIcon = findViewById(R.id.autoLaunchIcon)
        autoLaunchName = findViewById(R.id.autoLaunchName)
        soundBar = findViewById(R.id.soundBar)
        musicTitle = findViewById(R.id.musicTitle)
        homeTipView = findViewById(R.id.homeTipView)
        allAppsBtn = findViewById(R.id.allAppsBtn)
        settingsBtn = findViewById(R.id.settingsBtn)
        todoList = findViewById(R.id.todoList)
        todoDivider = findViewById(R.id.todoDivider)
        todoSection = findViewById(R.id.todoSection)
        todoTab = findViewById(R.id.todoTab)
        addTaskRow = findViewById(R.id.addTaskRow)
        todoTab.setOnClickListener {
            Prefs.setTodoCollapsed(this, !Prefs.todoCollapsed(this))
            applyTodoCollapsed()
        }
        applyTodoCollapsed()
        todoCount = findViewById(R.id.todoCount)
        todoUndo = findViewById(R.id.todoUndo)
        appListFrame = findViewById(R.id.appListFrame)
        scrubber = findViewById(R.id.alphabetScrubber)
        scrubber.onJump = { pos -> (appList.layoutManager as? LinearLayoutManager)?.scrollToPositionWithOffset(pos, 0) }
        headerGroup = findViewById(R.id.headerGroup)
        resultsGroup = findViewById(R.id.resultsGroup)
        // Footer shows / hides (todo while searching) move the results' bottom edge: re-fit the keyboard room
        resultsGroup.addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if (top != oldTop || bottom != oldBottom) resultsGroup.post { updateResultsImePadding() }
        }
        footerGroup = findViewById(R.id.footerGroup)
        navGroup = findViewById(R.id.navGroup)

        applyOrientation()
        setupInsets()

        IconStyle.apply(autoLaunchIcon)

        clockText.setOnClickListener { openClock() }
        // Re-fit when the clock's space changes (rotation, landscape panes)
        (clockText.parent as View).addOnLayoutChangeListener { _, l, _, r, _, ol, _, or, _ ->
            if (r - l != or - ol) fitClock()
        }

        // Home gesture: double-tap & long-press on empty space anywhere on the home screen. Fed from
        // dispatchTouchEvent, so it also works where the app list is short or squeezed by the keyboard.
        homeGestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (!gesturesAllowed() || !isEmptySpace(e)) return false
                dismissHomeTip()
                runGesture(Prefs.Gesture.DOUBLE_TAP)
                return true
            }
            override fun onLongPress(e: MotionEvent) {
                if (gesturesAllowed() && isEmptySpace(e)) runGesture(Prefs.Gesture.LONG_PRESS)
            }
        })

        adapter = AppAdapter(
            onClick = { app, view -> launchApp(app, view) },
            onLongClick = { app -> showAppOptions(app) }
        )
        appList.layoutManager = LinearLayoutManager(this)
        appList.adapter = adapter
        appList.defaultFocusHighlightEnabled = false
        appList.itemAnimator = null
        appList.setHasFixedSize(true)

        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) { filterApps(s.toString()) }
        })
        // Enter / "go" launches the top result
        searchInput.setOnEditorActionListener { _, actionId, event ->
            val hardwareEnter = event?.keyCode == KeyEvent.KEYCODE_ENTER
            val enter = actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE ||
                (hardwareEnter && event?.action == KeyEvent.ACTION_DOWN)
            if (enter) bestMatch?.let { launchApp(it, if (results == Results.AUTO) autoLaunchIcon else null) }
            // Also swallow Enter's key-up: unhandled, Android moves focus down to the results list.
            // It lands here after a hardware Enter in the todo box, which moves focus to search.
            enter || hardwareEnter
        }
        clearBtn.setOnClickListener { searchInput.text.clear(); searchInput.requestFocus() }

        todos = TodoStore.load(this)
        todoAdapter = InlineTodoAdapter()
        todoList.layoutManager = LinearLayoutManager(this)
        todoList.adapter = todoAdapter
        todoList.itemAnimator = DefaultItemAnimator().apply {
            supportsChangeAnimations = false
            addDuration = 140; removeDuration = 140; moveDuration = 160
        }
        findViewById<View>(R.id.addTodoBtn).setOnClickListener { showAddTodo() }
        screenTimeText.setOnClickListener { onScreenTimeClick() }
        settingsBtn.setOnClickListener {
            openSettingsTask()
        }
        updateTodoCount()

        allAppsBtn.setOnClickListener { if (showingAllApps) closeAllApps() else openAllApps() }

        mediaToggle.setOnClickListener {
            HeaderDividerHost.pulseClock()
            toggleMediaPanel()
        }
        mediaPrev.setOnClickListener { if (musicNeedsAccess) openNotificationAccess() else skipPrev() }
        mediaNext.setOnClickListener { if (musicNeedsAccess) openNotificationAccess() else skipNext() }
        mediaPlay.setOnClickListener { if (musicNeedsAccess) openNotificationAccess() else togglePlayPause() }
        musicTitle.setOnClickListener { if (musicNeedsAccess) openNotificationAccess() }
        mediaControls.setOnLongClickListener { openMusicPlayer(); true }
        ViewCompat.addAccessibilityAction(mediaControls, "next track") { _, _ -> skipNext(); true }
        ViewCompat.addAccessibilityAction(mediaControls, "previous track") { _, _ -> skipPrev(); true }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // Home screen: back only closes things, never leaves
                when {
                    showingAllApps -> closeAllApps()
                    mediaPanel.visibility == View.VISIBLE -> toggleMediaPanel()
                    searchInput.text.isNotEmpty() -> searchInput.text.clear()
                }
            }
        })

        Prefs.registerListener(this, prefsListener)
        AppRepository.addListener(appsListener)
        AppRepository.init(this)

        // Nav chrome is painted from the button style, not the palette sentinels
        allAppsBtn.setTag(R.id.tag_color_skip, true)
        settingsBtn.setTag(R.id.tag_color_skip, true)
        mediaToggle.setTag(R.id.tag_color_skip, true)
        findViewById<View>(R.id.addTodoLabel).setTag(R.id.tag_color_skip, true)

        applyUi()
        updateClock()
    }

    override fun onDestroy() {
        Prefs.unregisterListener(this, prefsListener)
        AppRepository.removeListener(appsListener)
        stopSoundBar()
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun onAppsChanged() {
        // Refresh whatever is on screen. Only auto-launch if the user is actively on the home screen
        // (e.g. typed before the first load finished), not because a package changed in the background.
        if (showingAllApps) { adapter.update(AppRepository.apps, "", Prefs.getHiddenApps(this)); updateScrubber() }
        else filterApps(searchInput.text.toString(), allowAutoLaunch = hasWindowFocus())
        bindFavorites()

        if (Prefs.isFirstLaunch(this)) { Prefs.setFirstLaunchDone(this); showFirstLaunchSetup() }
    }

    // --- Insets: pad for bars + keyboard, animated in sync with the keyboard ---

    private fun setupInsets() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        ViewCompat.setOnApplyWindowInsetsListener(rootLayout) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            navBottom = bars.bottom
            val imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
            val imeBottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            // A floating keyboard reports (almost) no height, so it would sit on top of the content.
            // Apps can't ask where it is, so keep clear the side chosen in settings.
            val docked = landscape && imeVisible && imeBottom >= dp(KEYBOARD_MIN_DOCKED_DP)
            floatingIme = landscape && imeVisible && !docked
            val reserve = if (floatingIme) minOf(dp(FLOATING_KEYBOARD_DP), v.width * 0.4f).toInt() else 0
            val onLeft = Prefs.floatingKeyboardLeft(this)
            v.setPadding(bars.left + (if (onLeft) reserve else 0), bars.top, bars.right + (if (onLeft) 0 else reserve), v.paddingBottom)
            // The home todo (and the bottom bar in its frame) stays put under the keyboard: tasks are
            // typed in the "add task" popup, which handles the keyboard itself. Only the results
            // list makes room for the keyboard ([updateResultsImePadding]).
            todoList.maxHeightPx = if (landscape) dp(72f).toInt() else todoList.xmlMaxHeightPx
            if (v.paddingBottom != bars.bottom) v.setPadding(v.paddingLeft, v.paddingTop, v.paddingRight, bars.bottom)
            // While the keyboard animates, onProgress drives the results padding frame-by-frame
            if (!imeAnimating) { imeBottomPx = if (imeVisible) imeBottom else 0; updateResultsImePadding() }
            // Remember the keyboard height, so the add-task popup opens straight at its final place
            if (imeVisible && imeBottom > 0) Prefs.setImeHeight(this, landscape, imeBottom)
            // The keyboard may be see-through: the todo and bottom bar hide while it's up
            val up = imeVisible && !floatingIme && imeBottom > bars.bottom
            if (docked != dockedIme || up != imeUp) { dockedIme = docked; imeUp = up; updateCompact() }
            WindowInsetsCompat.CONSUMED
        }
        ViewCompat.setWindowInsetsAnimationCallback(rootLayout,
            object : WindowInsetsAnimationCompat.Callback(DISPATCH_MODE_STOP) {
                override fun onPrepare(animation: WindowInsetsAnimationCompat) {
                    if (animation.typeMask and WindowInsetsCompat.Type.ime() != 0) imeAnimating = true
                }
                override fun onProgress(insets: WindowInsetsCompat, running: MutableList<WindowInsetsAnimationCompat>): WindowInsetsCompat {
                    imeBottomPx = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
                    updateResultsImePadding()
                    return insets
                }
                override fun onEnd(animation: WindowInsetsAnimationCompat) {
                    if (animation.typeMask and WindowInsetsCompat.Type.ime() != 0) {
                        imeAnimating = false
                        ViewCompat.requestApplyInsets(rootLayout)
                    }
                }
            })
    }

    /** The keyboard's height from the window bottom (0 when hidden). */
    private var imeBottomPx = 0
    private val imeLoc = IntArray(2)

    /**
     * Keeps the search results above the keyboard without moving anything else: [resultsGroup]
     * gets bottom padding for the part of the keyboard that overlaps it. Its bounds don't change, so
     * the todo / bottom bar frame below it stays where it is (under the keyboard).
     */
    private fun updateResultsImePadding() {
        if (!::resultsGroup.isInitialized) return
        val pad = if (imeBottomPx <= 0 || resultsGroup.height == 0) 0 else {
            resultsGroup.getLocationInWindow(imeLoc)
            val below = resultsGroup.rootView.height - (imeLoc[1] + resultsGroup.height)
            (imeBottomPx - below).coerceAtLeast(0)
        }
        if (resultsGroup.paddingBottom != pad) resultsGroup.setPadding(resultsGroup.paddingLeft, resultsGroup.paddingTop, resultsGroup.paddingRight, pad)
    }

    /**
     * Settings run in their own task (manifest taskAffinity), never on top of this home task: an app
     * screen inside the home task confuses recents/overview (the home task is never a recents card,
     * so overview had no current card and jumped to the far end, and "home" landed back on settings).
     * Each open starts settings fresh at its main page.
     */
    private fun openSettingsTask() {
        startActivity(Intent(this, SettingsActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Home pressed while already home
        resetHomeState()
        // Already home with the keyboard closed (e.g. with back): home brings it back. Coming from
        // another app, the window isn't focused yet and onWindowFocusChanged shows it instead.
        if (!Prefs.autoKeyboard(this)) hideKeyboard()
        else if (hasWindowFocus() && !Prefs.isFirstLaunch(this)) showKeyboard()
    }

    /**
     * Moves the groups between one column (portrait) and two panes (landscape). Views are moved rather
     * than recreating the activity, so rotating keeps the search text and the keyboard.
     */
    private fun applyOrientation() {
        val land = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        // The XML is already the portrait arrangement
        if (land == landscape) return
        landscape = land
        val focused = currentFocus
        val groups = listOf(headerGroup, resultsGroup, footerGroup, navGroup)
        groups.forEach { (it.parent as? ViewGroup)?.removeView(it) }
        rootLayout.removeAllViews()
        rootLayout.orientation = if (land) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL

        fun rows(height: Int, weight: Float = 0f) = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height, weight)
        val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
        if (land) {
            fun pane() = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            }
            val info = pane()
            info.addView(headerGroup, rows(wrap))
            // Pushes music + todo to the bottom of the pane
            info.addView(View(this), rows(0, 1f))
            info.addView(footerGroup, rows(wrap))
            val apps = pane()
            apps.addView(resultsGroup, rows(0, 1f))
            apps.addView(navGroup, rows(wrap))
            rootLayout.addView(info)
            val divider = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(1f).toInt(), ViewGroup.LayoutParams.MATCH_PARENT)
                setBackgroundColor(Palette.of(this@LauncherActivity).border)
            }
            rootLayout.addView(divider)
            rootLayout.addView(apps)
            infoPane = info
            paneDivider = divider
        } else {
            infoPane = null
            paneDivider = null
            rootLayout.addView(headerGroup, rows(wrap))
            rootLayout.addView(resultsGroup, rows(0, 1f))
            rootLayout.addView(footerGroup, rows(wrap))
            // Portrait: the nav shares the todo frame, under the separator
            footerGroup.addView(navGroup, rows(wrap))
        }
        // There's less height in landscape
        (clockText.layoutParams as ViewGroup.MarginLayoutParams).topMargin = dp(if (land) 16f else 32f).toInt()
        // New layout params drop the panel margins
        if (::todoAdapter.isInitialized) applyPanelFrames()
        focused?.requestFocus()
    }

    /**
     * Home frames. Portrait: the todo panel and the bottom nav share ONE frame (6dp cuts on the
     * top-start and bottom-end corners) with a separator line in the frame colour; with todo off
     * (or stepping aside for search / all apps) the frame holds the nav alone. Landscape: the nav
     * sits in the apps pane, so todo and nav get a frame each. Frosted glass in glass mode. The
     * 1dp stroke lines up with the search bar and the media panel ([FRAME_INSET_DP] from the edge,
     * the same in every theme and mode). The search bar gets the 6dp cuts too.
     */
    private fun applyPanelFrames() {
        val pal = Palette.of(this)
        // Never black: the theme surface like the settings items (the scrim in glass mode)
        val fill = HudScreen.panelFill()
        val footer = ChamferedFrame.attach(footerGroup, FOOTER_CHAMFER_DP, 0f, pal.border, fill = fill,
            contentPadDp = 0f, backdrop = true)
        setFrameMargins(footerGroup, footer)
        todoDivider.setBackgroundColor(pal.border)
        val h = dp(8f).toInt(); val v = dp(4f).toInt()
        if (navGroup.parent === footerGroup) {
            // Inside the shared frame: plain nav, no frame of its own
            if (navGroup.background != null) navGroup.background = null
            if (navGroup.paddingLeft != h || navGroup.paddingTop != v) navGroup.setPadding(h, v, h, v)
            clearMargins(navGroup)
        } else {
            val nav = ChamferedFrame.attach(navGroup, FOOTER_CHAMFER_DP, 0f, pal.border, fill = fill,
                contentPadDp = 0f, backdrop = true)
            val o = nav.outerPx().toInt()
            if (navGroup.paddingLeft != h + o || navGroup.paddingTop != v + o) navGroup.setPadding(h + o, v + o, h + o, v + o)
            setFrameMargins(navGroup, nav)
        }
        updateFooterVisibility()
        applySearchFrame()
    }

    /** The separator shows only between a visible todo and the nav; an empty frame hides. */
    private fun updateFooterVisibility() {
        val todo = todoSection.visibility == View.VISIBLE
        val navInside = navGroup.parent === footerGroup && navGroup.visibility == View.VISIBLE
        todoDivider.visibility = if (todo && navInside) View.VISIBLE else View.GONE
        footerGroup.visibility = if ((todo || navInside) && !imeUp) View.VISIBLE else View.GONE
    }

    /** The header's chevron collapses the todo to its header line (list and add-task row hidden); remembered. */
    private fun applyTodoCollapsed() {
        val collapsed = Prefs.todoCollapsed(this)
        val v = if (collapsed) View.GONE else View.VISIBLE
        todoList.visibility = v
        addTaskRow.visibility = v
        // The chevron points down to collapse, up to expand
        todoTab.rotation = if (collapsed) 180f else 0f
        todoTab.contentDescription = if (collapsed) "expand todo" else "collapse todo"
    }

    /**
     * Search bar: 1dp border, 6dp cuts on the top-start and bottom-end corners, the panel fill
     * (surface.1; frosted in glass mode), on [searchPanel], which keeps the field's size. Shadow
     * glows outside it into the 20dp side margins and the space above and below
     * ([ShadowMode.OUTSIDE]), so the containers up the tree must not clip it. With media controls
     * "below search bar" the now-playing panel sits in the same frame under a separator.
     */
    private fun applySearchFrame() {
        val f = (searchPanel.background as? ChamferedFrame) ?: ChamferedFrame()
        f.density = resources.displayMetrics.density
        f.chamferPx = dp(com.oni3xe.cybrlauncher.chromekit.Tokens.Shape.CHAMFER_DP)
        f.strokePx = dp(1f)
        f.borderColor = Palette.of(this).border
        f.fillColor = HudScreen.panelFill()
        f.allowShadow = true
        f.shadowMode = ShadowMode.OUTSIDE
        f.backdrop = true
        f.hook(searchPanel)
        if (searchPanel.background !== f) searchPanel.background = f else f.invalidateSelf()
        searchMediaDivider.setBackgroundColor(Palette.of(this).border)
        ChamferedFrame.unclip(searchPanel, levels = 4)
    }

    /** Stroke [FRAME_INSET_DP] from the sides (like the search bar), the glow room taken from it. */
    private fun setFrameMargins(view: View, frame: ChamferedFrame) {
        // The fade's faint tail may reach past the reserved room
        ChamferedFrame.unclip(view)
        val side = (dp(FRAME_INSET_DP) - frame.outerPx()).toInt().coerceAtLeast(0)
        val bottom = (dp(FRAME_BOTTOM_DP) - frame.outerPx()).toInt().coerceAtLeast(0)
        val lp = view.layoutParams as? ViewGroup.MarginLayoutParams ?: return
        if (lp.marginStart != side || lp.marginEnd != side || lp.bottomMargin != bottom) {
            lp.marginStart = side; lp.marginEnd = side; lp.bottomMargin = bottom
            view.layoutParams = lp
        }
    }

    private fun clearMargins(view: View) {
        val lp = view.layoutParams as? ViewGroup.MarginLayoutParams ?: return
        if (lp.marginStart != 0 || lp.marginEnd != 0 || lp.bottomMargin != 0) {
            lp.marginStart = 0; lp.marginEnd = 0; lp.bottomMargin = 0
            view.layoutParams = lp
        }
    }

    private fun resetHomeState() {
        cancelAutoLaunch()
        launchCooldown = false
        if (keepAllAppsOpen) {
            // Returning from app info - keep all apps open
            keepAllAppsOpen = false
            if (showingAllApps) return
        }
        if (showingAllApps) closeAllApps() else if (searchInput.text.isNotEmpty()) searchInput.text.clear()
        else showResults(Results.IDLE)
    }

    // --- Tips ---

    private fun updateHomeTip() {
        if (Prefs.homeTipShown(this)) { homeTipView.visibility = View.GONE; return }
        // Mention the two gestures people are most likely to try, as they're currently set
        homeTipView.text = listOf(Prefs.Gesture.SWIPE_DOWN to "pull down", Prefs.Gesture.DOUBLE_TAP to "double tap")
            .mapNotNull { (g, verb) ->
                Prefs.gesture(this, g).takeIf { it.isNotEmpty() }?.let { "$verb: ${GestureActions.label(this, it).lowercase()}" }
            }.joinToString("\n\n")
        homeTipView.visibility = if (homeTipWanted(results)) View.VISIBLE else View.GONE
    }

    /** The tip only shows on the idle home screen, and not at all when both its gestures are set to none. */
    private fun homeTipWanted(state: Results) = state == Results.IDLE && !showingAllApps && homeTipView.text.isNotEmpty()

    private fun dismissHomeTip() {
        if (!Prefs.homeTipShown(this)) {
            Prefs.setHomeTipShown(this)
            homeTipView.animate().alpha(0f).setDuration(150).withEndAction {
                homeTipView.visibility = View.GONE; homeTipView.alpha = 1f
            }.start()
        }
    }

    // --- Gestures ---

    /** Not on anything you can tap: the clock, search, todo, music bar, buttons or an app row. */
    private fun isEmptySpace(e: MotionEvent): Boolean {
        if (startsIn(e, clockText, screenTimeText, searchTopSlot, homeDock,
                autoLaunchBar, todoSection, navGroup)) return false
        if (!appList.isShown || !appList.getGlobalVisibleRect(hitRect)) return true
        if (!hitRect.contains(e.rawX.toInt(), e.rawY.toInt())) return true
        return appList.findChildViewUnder(e.rawX - hitRect.left, e.rawY - hitRect.top) == null
    }

    /**
     * Home gestures only run on the plain home screen. While searching or in all apps the screen is a
     * list, where a stray double tap (lock) or a swipe would interrupt picking an app.
     */
    private fun gesturesAllowed() = !showingAllApps && searchInput.text.isNullOrEmpty()

    /** Runs whatever the user put on [g] in settings → gestures. Returns false if it's set to "none". */
    private fun runGesture(g: Prefs.Gesture): Boolean {
        val code = Prefs.gesture(this, g)
        if (code.isEmpty()) return false
        lastGesture = g
        if (g == Prefs.Gesture.LONG_PRESS) appList.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
        return GestureActions.run(this, code, this)
    }

    // GestureActions.Host
    override fun expandNotifications() = expandStatusBar("expandNotificationsPanel")
    override fun expandQuickSettings() = expandStatusBar("expandSettingsPanel")

    override fun launchApp(key: String) {
        val app = AppRepository.apps.firstOrNull { it.key == key }
        if (app != null) { launchApp(app); return }
        try {
            packageManager.getLaunchIntentForPackage(key)?.let {
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(it)
            } ?: Toast.makeText(this, "app not found - check gesture settings", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {}
    }

    override fun lockScreen() {
        if (!LockAccessibilityService.isSupported) {
            CyberDialog.confirm(this, title = "screen lock unavailable",
                message = "locking the screen needs android 9 or newer.\n\nyou can set ${lastGesture.title} to do something else in settings → gestures.",
                positiveText = "ok", onPositive = {})
            return
        }
        if (LockAccessibilityService.instance?.lock() == true) return
        CyberDialog.confirm(this,
            title = "enable screen lock",
            message = "to lock the screen with ${lastGesture.title}, cybr-launcher needs accessibility permission.\n\nonly the lock action is used - no data is read or collected.",
            positiveText = "open settings",
            negativeText = "cancel",
            onPositive = { SpecialAccess.open(this, Settings.ACTION_ACCESSIBILITY_SETTINGS) }
        )
    }

    // --- Settings-driven UI ---

    private lateinit var glitchOverlay: com.oni3xe.chromekit.views.GlitchOverlayView

    private fun pauseGlitch() {
        glitchOverlay.spec = null
        glitchOverlay.visibility = View.GONE
    }

    private fun applyGlitch() {
        // Theme main + accent; the spec's tint switches it to the main colour only, at a higher alpha
        glitchOverlay.primary = ThemeColor.RED
        glitchOverlay.secondary = ThemeColor.CYAN
        // Visible BEFORE the spec: setting the spec (re)starts the timer only if the view is shown
        val spec = Prefs.glitch(this)
        glitchOverlay.visibility = if (spec == null) View.GONE else View.VISIBLE
        glitchOverlay.spec = spec
    }

    private fun applyUi() {
        uiDirty = false
        applyGlitch()
        applyPalette()
        HeaderDividerHost.noteTheme()
        IconStyle.apply(autoLaunchIcon)
        @Suppress("NotifyDataSetChanged") adapter.notifyDataSetChanged()
        applyHomeVisibility()
        applyFont()
        updateMusicBarVisibility()
        applyAppListLayout()
        updateHomeTip()
        bindFavorites()
        clockFormat = null
        updateClock()
        if (showingAllApps) { adapter.update(AppRepository.apps, "", Prefs.getHiddenApps(this)); updateScrubber() }
        // The floating keyboard side may have changed
        ViewCompat.requestApplyInsets(rootLayout)
    }

    private fun applyPalette() {
        Palette.applyToActivity(this)
        paneDivider?.setBackgroundColor(Palette.of(this).border)
        if (::soundBar.isInitialized) soundBar.setBarColor(Prefs.soundBarColor(this))
        if (::mediaPanel.isInitialized) applyMediaFrames()
        applyPanelFrames()
        todoAdapter.notifyDataSetChanged()
        adapter.notifyDataSetChanged()
    }

    private fun applyFont() {
        val tf = FontManager.getTypeface(this)
        val m = FontManager.sizeMultiplier(this)

        FontManager.applyTo(rootLayout, tf, m, skip = setOf(clockText))
        HeaderDividerHost.setClockTypeface(Typeface.create(tf, Typeface.BOLD))
        fitClock()

        adapter.setTypeface(tf, m)
        todoAdapter.setTypeface(tf, m)
        scrubber.setTypeface(tf)

        // Icon size follows the text size, so re-apply after a font size change
        applyNavButtons()
    }

    override fun onResume() {
        super.onResume()
        if (uiDirty) applyUi()

        handler.removeCallbacks(clockRunnable); handler.post(clockRunnable)
        handler.removeCallbacks(ramRunnable)
        if (Prefs.showRam(this)) handler.post(ramRunnable)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(clockRunnable)
        handler.removeCallbacks(ramRunnable)
        cancelAutoLaunch()
    }

    // Start/stop, not resume/pause: the home screen is still visible while paused (an app opening over
    // it, a dialog-style activity), and the bar would read "no music playing" during that
    override fun onStart() {
        super.onStart()
        started = true
        startMusic()
        updateSoundBar()
        applyGlitch()
        Wallpaper.prepare(this)
        if (appsDirty) { appsDirty = false; onAppsChanged() }
    }

    /**
     * Stopped (another app, recents or the screen off on top): everything that runs on its own
     * stops here and nothing touches views, focus, the keyboard, windows or tasks until onStart.
     * With a 3rd-party home, the system's fallback recents reloads (and snaps back to its hidden
     * home tile) on every task-stack change, so the home task must stay completely still.
     */
    override fun onStop() {
        super.onStop()
        started = false
        handler.removeCallbacks(clockRunnable)
        handler.removeCallbacks(ramRunnable)
        cancelAutoLaunch()
        pauseGlitch()
        stopSoundBar()
        stopMusic()
    }

    // Reset just before showing again (not while stopped), so returning home shows a clean screen
    override fun onRestart() {
        super.onRestart()
        resetHomeState()
    }

    /** Under memory pressure in the background, drop the wallpaper caches (rebuilt on the next start). */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        @Suppress("DEPRECATION")
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND && !started) Wallpaper.trim()
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        dateFormat = SimpleDateFormat("EEEE, MMM d", Locale.getDefault())
        clockFormat = null
        updateClock()
        applyOrientation()
        updateCompact()
        ViewCompat.requestApplyInsets(rootLayout)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // On first launch the welcome prompt is about to open (once apps load); showing the keyboard
        // now would make it flash open and shut. It opens normally once the prompts are dismissed.
        if (Prefs.isFirstLaunch(this)) return
        if (hasFocus && !showingAllApps && Prefs.autoKeyboard(this)) showKeyboard()
    }

    // --- First launch ---

    /**
     * One welcome prompt instead of three in a row: a tip, a way into settings, and - only when it isn't
     * already - setting cybr-launcher as the default launcher. The now playing bar and the rest live in settings.
     */
    private fun showFirstLaunchSetup() {
        val isDefault = isDefaultLauncher()
        val openSettings = { openSettingsTask() }
        val message = "type to launch any app - one match opens on its own.\n\n" +
            "tip: long press an app to give it a keyword, like \"wa\" for whatsapp.\n\n" +
            "fonts, gestures, the now playing bar and more are in settings." +
            (if (isDefault) "" else "\n\nset cybr-launcher as your default launcher so it opens when you press home.")
        if (isDefault) {
            CyberDialog.confirm(this, title = "welcome to cybr-launcher", message = message,
                negativeText = "later", onNegative = {},
                positiveText = "settings", onPositive = { openSettings() })
        } else {
            CyberDialog.confirm(this, title = "welcome to cybr-launcher", message = message,
                negativeText = "later", onNegative = {},
                neutralText = "settings", onNeutral = { openSettings() },
                positiveText = "set default",
                onPositive = { try { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) } catch (_: Exception) {} })
        }
    }

    private fun isDefaultLauncher(): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName == packageName
    }

    // --- Swipes (down / up / left / right) on the home screen ---

    /**
     * True when [ev] starts in the system gesture area (gesture nav's bottom home/recents strip and
     * the side back edges). Those touches belong to the system: the launcher's own swipes, double tap
     * and long press must not also fire there, or they race the home/overview transition.
     */
    private fun inSystemGestureArea(ev: MotionEvent): Boolean {
        val root = window.decorView
        val insets = ViewCompat.getRootWindowInsets(root) ?: return false
        val g = insets.getInsets(WindowInsetsCompat.Type.systemGestures() or WindowInsetsCompat.Type.mandatorySystemGestures())
        root.getLocationOnScreen(edgeLoc)
        val x = ev.rawX - edgeLoc[0]
        val y = ev.rawY - edgeLoc[1]
        return x < g.left || x > root.width - g.right || y < g.top || y > root.height - g.bottom
    }
    private val edgeLoc = IntArray(2)
    private var edgeTouch = false

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) edgeTouch = inSystemGestureArea(ev)
        // Watches every touch for double tap / long press; it never consumes them. Not for touches
        // that start in the system gesture area (they're the system's home/back/recents gestures).
        if (!edgeTouch) homeGestureDetector.onTouchEvent(ev)
        else if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            // Drop any half-seen double tap / long press so it can't fire under a system gesture
            val cancel = MotionEvent.obtain(ev).apply { action = MotionEvent.ACTION_CANCEL }
            homeGestureDetector.onTouchEvent(cancel)
            cancel.recycle()
        }
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pullStartX = ev.rawX; pullStartY = ev.rawY; pullTriggered = false
                // Only watch directions that have an action, and never steal a scroll from a list
                // that can still move that way, or a horizontal drag inside the music bar / text boxes.
                // Never from the system gesture area.
                val home = gesturesAllowed() && !edgeTouch
                swipeDown = home && Prefs.gesture(this, Prefs.Gesture.SWIPE_DOWN).isNotEmpty() && !startsInList(ev, -1)
                swipeUp = home && Prefs.gesture(this, Prefs.Gesture.SWIPE_UP).isNotEmpty() && !startsInList(ev, 1)
                val sideways = home && !startsIn(ev, homeDock, searchPanel)
                swipeLeft = sideways && Prefs.gesture(this, Prefs.Gesture.SWIPE_LEFT).isNotEmpty()
                swipeRight = sideways && Prefs.gesture(this, Prefs.Gesture.SWIPE_RIGHT).isNotEmpty()
            }
            MotionEvent.ACTION_MOVE -> if (!pullTriggered) {
                val dx = ev.rawX - pullStartX
                val dy = ev.rawY - pullStartY
                val g = when {
                    swipeDown && dy > pullThreshold && dy > abs(dx) * 2 -> Prefs.Gesture.SWIPE_DOWN
                    swipeUp && -dy > pullThreshold && -dy > abs(dx) * 2 -> Prefs.Gesture.SWIPE_UP
                    swipeRight && dx > pullThreshold && dx > abs(dy) * 2 -> Prefs.Gesture.SWIPE_RIGHT
                    swipeLeft && -dx > pullThreshold && -dx > abs(dy) * 2 -> Prefs.Gesture.SWIPE_LEFT
                    else -> null
                }
                if (g != null) {
                    pullTriggered = true
                    // Cancel the gesture for children so nothing is left in a pressed state
                    val cancel = MotionEvent.obtain(ev).apply { action = MotionEvent.ACTION_CANCEL }
                    super.dispatchTouchEvent(cancel)
                    cancel.recycle()
                    dismissHomeTip()
                    runGesture(g)
                    return true
                }
            }
        }
        if (pullTriggered) {
            if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) pullTriggered = false
            return true
        }
        return super.dispatchTouchEvent(ev)
    }

    /** Touch started in a list that can still scroll in [direction] (-1 = up, 1 = down). */
    private fun startsInList(ev: MotionEvent, direction: Int) =
        listOf(appList, todoList).any { it.canScrollVertically(direction) && startsIn(ev, it) }

    private fun startsIn(ev: MotionEvent, vararg views: View) = views.any { v ->
        v.isShown && v.getGlobalVisibleRect(hitRect) && hitRect.contains(ev.rawX.toInt(), ev.rawY.toInt())
    }

    @SuppressLint("WrongConstant")
    private fun expandStatusBar(method: String) {
        try { Class.forName("android.app.StatusBarManager").getMethod(method).invoke(getSystemService("statusbar")) }
        catch (_: Exception) {
            val what = if (method == "expandSettingsPanel") "quick settings" else "notifications"
            Toast.makeText(this, "can't open $what on this phone - try another gesture action", Toast.LENGTH_SHORT).show()
        }
    }

    // --- Media ---

    private fun startMusic() {
        if (sessionsListener != null) return
        val msm = getSystemService(MediaSessionManager::class.java) ?: return
        val component = ComponentName(this, MusicNotificationListener::class.java)
        try {
            val l = MediaSessionManager.OnActiveSessionsChangedListener { bindController(pickController(it)) }
            msm.addOnActiveSessionsChangedListener(l, component, handler)
            sessionsListener = l
            musicNeedsAccess = false
            bindController(pickController(msm.getActiveSessions(component)))
        } catch (_: SecurityException) {
            musicNeedsAccess = true
            bindController(null)
            musicTitle.text = "tap to allow music access"
        }
    }

    private fun stopMusic() {
        sessionsListener?.let { l ->
            try { getSystemService(MediaSessionManager::class.java)?.removeOnActiveSessionsChangedListener(l) } catch (_: Exception) {}
        }
        sessionsListener = null
        bindController(null)
    }

    private fun pickController(ctrls: List<MediaController>?): MediaController? =
        ctrls?.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: ctrls?.firstOrNull()

    private fun bindController(c: MediaController?) {
        if (activeController?.sessionToken != c?.sessionToken) {
            try { activeController?.unregisterCallback(mediaCallback) } catch (_: Exception) {}
            activeController = c
            c?.registerCallback(mediaCallback, handler)
        }
        if (c == null) {
            musicTitle.text = if (musicNeedsAccess) "tap to allow music access" else "nothing playing"
            updatePlayIcon(null)
            updateSoundBar()
            return
        }
        displayMeta(c.metadata)
        updatePlayIcon(c.playbackState)
        updateSoundBar()
    }

    private fun displayMeta(meta: MediaMetadata?) {
        if (meta == null) { musicTitle.text = "nothing playing"; return }
        val t = meta.getString(MediaMetadata.METADATA_KEY_TITLE) ?: meta.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: "unknown"
        val a = meta.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: ""
        musicTitle.text = if (a.isNotEmpty()) "$t · $a" else t
    }

    private fun updatePlayIcon(s: PlaybackState?) {
        // Drawn icons, not ▶/⏸ characters: Samsung's font forces ⏸ to a colour emoji
        val playing = s?.state == PlaybackState.STATE_PLAYING
        mediaPlay.setImageResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play)
        mediaPlay.contentDescription = if (playing) "pause" else "play"
        val enabled = musicNeedsAccess || activeController != null
        val alpha = if (enabled) 1f else 0.4f
        mediaPrev.alpha = alpha
        mediaNext.alpha = alpha
        mediaPlay.alpha = alpha
    }

    private fun togglePlayPause() {
        val c = activeController ?: return
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) {
            c.transportControls.pause()
            mediaPlay.setImageResource(R.drawable.ic_play)
            mediaPlay.contentDescription = "play"
        } else {
            c.transportControls.play()
            mediaPlay.setImageResource(R.drawable.ic_pause)
            mediaPlay.contentDescription = "pause"
        }
    }
    private fun skipNext() { activeController?.transportControls?.skipToNext() }
    private fun skipPrev() { activeController?.transportControls?.skipToPrevious() }
    private fun openMusicPlayer() {
        activeController?.let { c -> packageManager.getLaunchIntentForPackage(c.packageName)?.let { it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(it); return } }
        try { startActivity(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
    }
    private fun openNotificationAccess() = SpecialAccess.open(this, Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)

    private fun updateMusicBarVisibility() {
        updateCompact()
    }

    /**
     * While searching or browsing all apps, the todo section steps aside so the results get the space.
     * The music-note toggle stays in the bottom nav (including all apps and search). The panel still
     * opens under the favorites / search field, collapses while searching so the list keeps the room,
     * and hides with the dock in all apps.
     */
    private fun updateCompact() {
        // Landscape results have their own pane, so only a docked keyboard's lost height matters there.
        // Tasks are typed in a popup, so the header and todo never have to make room for one.
        val compact = if (landscape) dockedIme else showingAllApps || searchInput.text.isNotBlank()
        headerGroup.visibility = View.VISIBLE
        val todo = if (compact || !Prefs.showTodo(this)) View.GONE else View.VISIBLE
        if (todoSection.visibility != todo) todoSection.visibility = todo
        homeDock.visibility = if (showingAllApps) View.GONE else View.VISIBLE
        applyMediaPanel(animate = false)
        // Beside a docked keyboard the results only have room for a row or two without these buttons
        navGroup.visibility = if (imeUp || (landscape && dockedIme && searchInput.text.isNotBlank())) View.GONE else View.VISIBLE
        updateFooterVisibility()
        // Stays visible in all apps even if hidden, as it's the way to close it
        allAppsBtn.visibility = if (Prefs.showAllAppsButton(this) || showingAllApps) View.VISIBLE else View.GONE
        settingsBtn.visibility = if (Prefs.showSettingsButton(this)) View.VISIBLE else View.GONE
        updatePanes()
    }

    /** With everything on the left hidden, search and apps take the whole width instead of half. */
    private fun updatePanes() {
        val info = infoPane ?: return
        val hasContent = listOf(clockText, dateText, ramText, screenTimeText, homeDock, todoSection)
            .any { it.visibility == View.VISIBLE }
        val v = if (hasContent) View.VISIBLE else View.GONE
        info.visibility = v
        paneDivider?.visibility = v
    }


    private var soundBarFallbackNotified = false
    private var soundBarDeniedNotified = false
    private var mediaPanelAnimator: ValueAnimator? = null

    private fun isMusicPlaying() =
        activeController?.playbackState?.state == PlaybackState.STATE_PLAYING

    private fun searchingHome() = !showingAllApps && searchInput.text.isNotBlank() && !landscape

    private fun toggleMediaPanel() {
        // Popup: the music button opens the media console as a centred popup over home
        if (Prefs.mediaPosition(this) == Prefs.MEDIA_POPUP) {
            if (mediaPopup == null) openMediaPopup() else mediaPopup?.dismiss()
            return
        }
        // The toggle lives in the nav bar and stays visible in all apps; opening it returns home first
        if (showingAllApps) {
            Prefs.setMediaPanelExpanded(this, true)
            if (searchInput.text.isNotEmpty()) searchInput.text.clear()
            setAllAppsMode(false)
            return
        }
        Prefs.setMediaPanelExpanded(this, !Prefs.mediaPanelExpanded(this))
        applyMediaPanel(animate = true)
    }

    /**
     * The music-note toggle sits in the bottom nav. Where the panel opens follows Appearance >
     * media controls position: below the pinned apps (default; its own frame, 20dp inset like the
     * search bar), below the search bar (inside the search bar's frame, under a separator), or as a
     * popup ([openMediaPopup]). Inline, it collapses while searching and hides in all apps.
     */
    private fun applyMediaPanel(animate: Boolean) {
        if (!::mediaPanel.isInitialized) return
        val pos = Prefs.mediaPosition(this)
        if (pos != Prefs.MEDIA_POPUP) mediaPopup?.dismiss()
        applyMediaFrames()
        if (pos == Prefs.MEDIA_POPUP) {
            setMediaPanelVisible(mediaPopup != null, animate = false)
            return
        }
        val wantOpen = Prefs.mediaPanelExpanded(this) &&
            (pos == Prefs.MEDIA_BELOW_SEARCH || homeDock.visibility == View.VISIBLE) &&
            !showingAllApps &&
            !searchingHome()
        setMediaPanelVisible(wantOpen, animate)
    }

    /** Moves [mediaPanel] into [parent] (at the end) if it isn't there yet. */
    private fun moveMediaPanel(parent: ViewGroup) {
        if (mediaPanel.parent === parent) return
        mediaPanelAnimator?.cancel()
        (mediaPanel.parent as? ViewGroup)?.removeView(mediaPanel)
        parent.addView(mediaPanel, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    private fun setMargins(view: View, side: Int, top: Int) {
        val lp = view.layoutParams as? ViewGroup.MarginLayoutParams ?: return
        if (lp.marginStart != side || lp.marginEnd != side || lp.topMargin != top) {
            lp.marginStart = side; lp.marginEnd = side; lp.topMargin = top
            view.layoutParams = lp
        }
    }

    private fun applyMediaFrames() {
        val pal = Palette.of(this)
        when (Prefs.mediaPosition(this)) {
            Prefs.MEDIA_BELOW_SEARCH -> {
                // Same frame as the search bar: no frame of its own
                moveMediaPanel(searchPanel)
                if (mediaPanel.background != null) mediaPanel.background = null
                if (mediaPanel.paddingLeft != 0 || mediaPanel.paddingTop != 0) mediaPanel.setPadding(0, 0, 0, 0)
                setMargins(mediaPanel, 0, 0)
            }
            Prefs.MEDIA_POPUP -> {
                // Lives in the popup while it's open; parked (hidden) in the dock otherwise
                if (mediaPopup == null) moveMediaPanel(homeDock)
                if (mediaPanel.background != null) mediaPanel.background = null
                val pad = dp(4f).toInt()
                if (mediaPanel.paddingLeft != pad) mediaPanel.setPadding(pad, 0, pad, 0)
                setMargins(mediaPanel, 0, 0)
            }
            else -> {
                moveMediaPanel(homeDock)
                val f = ChamferedFrame.attach(
                    mediaPanel,
                    chamferDp = PANEL_CHAMFER_DP,
                    glowDp = 0f,
                    border = pal.border,
                    // Never black: the theme surface like the settings items (the scrim in glass mode)
                    fill = HudScreen.panelFill(),
                    contentPadDp = PANEL_CHAMFER_DP,
                    backdrop = true,
                )
                // 20dp inset like the search bar; the glow room comes out of it so the 1dp strokes line up
                setMargins(mediaPanel, (dp(FRAME_INSET_DP) - f.outerPx()).toInt().coerceAtLeast(0), dp(MEDIA_TOP_DP).toInt())
                ChamferedFrame.unclip(mediaPanel)
            }
        }
        updateSearchMediaDivider()
        mediaDivider.setBackgroundColor(pal.border)
        val icon = ColorStateList.valueOf(pal.option)
        mediaPrev.imageTintList = icon
        mediaPlay.imageTintList = icon
        mediaNext.imageTintList = icon
        applyNavButtons()
    }

    /** The separator between the search field and the media panel shows only while they share the frame. */
    private fun updateSearchMediaDivider() {
        val show = mediaPanel.parent === searchPanel && mediaPanel.visibility == View.VISIBLE
        searchMediaDivider.visibility = if (show) View.VISIBLE else View.GONE
    }

    /** Media controls "popup": the now-playing console in a centred chromekit popup over home. */
    private fun openMediaPopup() {
        if (mediaPopup != null) return
        val host = FrameLayout(this)
        mediaPanelAnimator?.cancel()
        (mediaPanel.parent as? ViewGroup)?.removeView(mediaPanel)
        host.addView(mediaPanel, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        // Popup only: a media volume slider beside the close button (not in the inline positions)
        mediaPopup = CyberDialog.popup(this, "now playing", host, footerStart = CyberDialog.mediaVolumeSlider(this)) {
            mediaPopup = null
            (mediaPanel.parent as? ViewGroup)?.removeView(mediaPanel)
            setMediaPanelVisible(false, animate = false)
            applyMediaPanel(animate = false)
        }
        applyMediaFrames()
        setMediaPanelVisible(true, animate = false)
    }

    private fun setMediaPanelVisible(show: Boolean, animate: Boolean) {
        applyNavButtons()
        mediaPanelAnimator?.cancel()
        if (show) {
            mediaPanel.visibility = View.VISIBLE
            updateSearchMediaDivider()
            updateSoundBar()
            if (!animate) {
                mediaPanel.layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT
                mediaPanel.requestLayout()
                return
            }
            val lp = mediaPanel.layoutParams as ViewGroup.MarginLayoutParams
            val parentW = (mediaPanel.parent as View).width.takeIf { it > 0 } ?: homeDock.width
            val inner = (parentW - lp.marginStart - lp.marginEnd).coerceAtLeast(0)
            mediaPanel.layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT
            mediaPanel.measure(
                View.MeasureSpec.makeMeasureSpec(inner, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            )
            val end = mediaPanel.measuredHeight
            mediaPanel.layoutParams.height = 0
            mediaPanel.requestLayout()
            animatePanelHeight(0, end) {
                mediaPanel.layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT
                mediaPanel.requestLayout()
            }
        } else {
            stopSoundBar()
            if (mediaPanel.visibility != View.VISIBLE) return
            if (!animate) {
                mediaPanel.visibility = View.GONE
                mediaPanel.layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT
                updateSearchMediaDivider()
                return
            }
            animatePanelHeight(mediaPanel.height, 0) {
                mediaPanel.visibility = View.GONE
                mediaPanel.layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT
                updateSearchMediaDivider()
            }
        }
    }

    private fun animatePanelHeight(from: Int, to: Int, onEnd: () -> Unit) {
        val anim = ValueAnimator.ofInt(from, to)
        anim.duration = PANEL_ANIM_MS
        anim.addUpdateListener { va ->
            mediaPanel.layoutParams.height = va.animatedValue as Int
            mediaPanel.requestLayout()
        }
        anim.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: android.animation.Animator) = onEnd()
        })
        mediaPanelAnimator = anim
        anim.start()
    }

    /**
     * When the sound bar setting is on, the bars area is the slider height plus a little padding,
     * so changing the slider resizes the open panel. Off: only the 48dp control bar remains.
     * Bars stay flat (no capture) when nothing is playing.
     */
    private fun updateSoundBar() {
        if (!::soundBar.isInitialized) return
        val showArea = mediaPanel.visibility == View.VISIBLE && Prefs.showSoundBar(this)
        val pad = dp(4f).toInt()
        val h = dp(Prefs.soundBarHeight(this).toFloat()).toInt() + pad * 2
        if (soundBar.paddingTop != pad || soundBar.paddingBottom != pad) {
            soundBar.setPadding(soundBar.paddingLeft, pad, soundBar.paddingRight, pad)
        }
        if (soundBar.layoutParams.height != h) {
            soundBar.layoutParams = soundBar.layoutParams.apply { height = h }
        }
        soundBar.setBarColor(Prefs.soundBarColor(this))
        if (!showArea) {
            stopSoundBar()
            soundBar.visibility = View.GONE
            mediaDivider.visibility = View.GONE
            return
        }
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            // Revoked after it was enabled. Don't request here, and don't play a stand-in animation.
            Prefs.setShowSoundBar(this, false)
            stopSoundBar()
            soundBar.visibility = View.GONE
            mediaDivider.visibility = View.GONE
            notifySoundBarDenied()
            return
        }
        soundBar.visibility = View.VISIBLE
        mediaDivider.visibility = View.VISIBLE
        if (isMusicPlaying()) {
            soundBar.setActive(true)
            startSoundCapture()
        } else {
            stopSoundBar()
        }
    }

    private fun startSoundCapture() {
        if (soundBar.isCapturing()) return
        if (soundBar.startCapture()) return
        soundBar.startFallback()
        notifySoundBarFallback()
    }

    private fun stopSoundBar() {
        if (!::soundBar.isInitialized) return
        soundBar.setActive(false)
        soundBar.stopCapture()
    }

    private fun notifySoundBarFallback() {
        if (soundBarFallbackNotified) return
        soundBarFallbackNotified = true
        Toast.makeText(this, "can't read audio, using a simple animation instead", Toast.LENGTH_SHORT).show()
    }

    private fun notifySoundBarDenied() {
        if (soundBarDeniedNotified) return
        soundBarDeniedNotified = true
        Toast.makeText(
            this,
            "microphone access is off, so the sound bar stays off. nothing is recorded or sent.",
            Toast.LENGTH_LONG,
        ).show()
    }

    // --- Todo ---

    /** The + under the tasks: a centred chromekit popup with the task text and an "important" box. */
    private fun showAddTodo() {
        CyberDialog.addTask(this, Prefs.imeHeight(this, landscape)) { text, important -> addTodo(text, important) }
    }

    private fun addTodo(text: String, important: Boolean) {
        val t = text.trim(); if (t.isEmpty()) return
        todos.add(TodoItem(System.currentTimeMillis(), t, false, important))
        saveTodos()
        todoAdapter.notifyItemInserted(todos.size - 1)
        todoList.scrollToPosition(todos.size - 1)
    }

    private fun saveTodos() { TodoStore.save(this, todos); updateTodoCount() }

    private val hideUndo = Runnable { todoUndo.visibility = View.GONE; updateTodoCount() }

    /** Delete sits next to "important", so a removal can be undone for a few seconds. */
    private fun offerUndo(item: TodoItem, position: Int) {
        handler.removeCallbacks(hideUndo)
        todoCount.visibility = View.GONE
        todoUndo.visibility = View.VISIBLE
        todoUndo.setOnClickListener {
            handler.removeCallbacks(hideUndo)
            val at = position.coerceIn(0, todos.size)
            todos.add(at, item); saveTodos(); todoAdapter.notifyItemInserted(at)
            hideUndo.run()
        }
        handler.postDelayed(hideUndo, 5000)
    }

    private fun updateTodoCount() {
        todoCount.visibility = if (todoUndo.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        todoCount.text = todos.count { !it.done }.let { if (it > 0) "$it" else "" }
    }

    inner class InlineTodoAdapter : RecyclerView.Adapter<InlineTodoAdapter.VH>() {
        private var typeface: Typeface = Typeface.MONOSPACE
        private var mult = 1f

        init { setHasStableIds(true) }

        fun setTypeface(tf: Typeface, m: Float) {
            if (tf == typeface && m == mult) return
            typeface = tf; mult = m
            notifyItemRangeChanged(0, todos.size)
        }

        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val checkBox: ImageView = v.findViewById(R.id.checkBox)
            val todoText: TextView = v.findViewById(R.id.todoText)
            val importantBtn: ImageView = v.findViewById(R.id.importantBtn)
            val removeBtn: ImageView = v.findViewById(R.id.removeBtn)

            init {
                // Position is read at click time - the bind-time position goes stale after removals
                val toggleDone = View.OnClickListener { edit { it.copy(done = !it.done) } }
                checkBox.setOnClickListener(toggleDone)
                todoText.setOnClickListener(toggleDone)
                importantBtn.setOnClickListener { edit { it.copy(important = !it.important) } }
                removeBtn.setOnClickListener {
                    val p = bindingAdapterPosition
                    if (p != RecyclerView.NO_POSITION) {
                        val removed = todos.removeAt(p); saveTodos(); notifyItemRemoved(p)
                        offerUndo(removed, p)
                    }
                }
                // Rows are one line; long press shows the whole task and lets it be changed
                todoText.setOnLongClickListener {
                    val p = bindingAdapterPosition
                    if (p == RecyclerView.NO_POSITION) return@setOnLongClickListener false
                    val id = todos[p].id
                    CyberDialog.textInput(this@LauncherActivity, "edit task", "task", todos[p].text) { text ->
                        val i = todos.indexOfFirst { it.id == id }
                        if (i >= 0 && text.isNotEmpty()) { todos[i] = todos[i].copy(text = text); saveTodos(); notifyItemChanged(i) }
                    }
                    true
                }
            }

            private fun edit(f: (TodoItem) -> TodoItem) {
                val p = bindingAdapterPosition
                if (p == RecyclerView.NO_POSITION) return
                todos[p] = f(todos[p]); saveTodos(); notifyItemChanged(p)
            }
        }

        override fun getItemId(position: Int) = todos[position].id
        override fun getItemCount() = todos.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            VH(LayoutInflater.from(parent.context).inflate(R.layout.item_todo_inline, parent, false))

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = todos[position]
            holder.todoText.typeface = typeface
            holder.todoText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f * mult)
            // chromekit warning marker: important todos read "! " in red
            holder.todoText.text = if (item.important && !item.done) "! ${item.text}" else item.text
            holder.checkBox.setImageResource(if (item.done) R.drawable.ic_check_on else R.drawable.ic_check_off)
            holder.checkBox.alpha = if (item.done) 0.4f else 1f

            val strike = if (item.done) holder.todoText.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                         else holder.todoText.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
            holder.todoText.paintFlags = strike
            holder.todoText.alpha = if (item.done) 0.3f else 1f
            val pal = Palette.of(this@LauncherActivity)
            val color = when {
                item.important && !item.done -> pal.important
                item.done -> pal.taskDone
                else -> pal.task
            }
            holder.todoText.setTextColor(color)
            holder.checkBox.imageTintList = ColorStateList.valueOf(color)
            holder.importantBtn.imageTintList = ColorStateList.valueOf(if (item.important) pal.important else pal.muted)
            holder.removeBtn.imageTintList = ColorStateList.valueOf(pal.muted)
            // Palette.applyTo skips RecyclerView rows: paint the chromekit press here
            HudPress.row(holder.checkBox); HudPress.row(holder.importantBtn); HudPress.row(holder.removeBtn)
        }
    }

    // --- App options ---

    private fun showAppOptions(app: AppInfo) {
        cancelAutoLaunch()
        val isHidden = app.key in Prefs.getHiddenApps(this)
        val currentKeyword = Prefs.getKeywords(this)[app.key] ?: ""

        // The app's own shortcuts first ("new chat", "navigate home"…), like other launchers show them
        val shortcuts = AppShortcuts.forPackage(this, app.packageName, app.user).take(4)
        val pinned = Prefs.isFavorite(this, app.key)
        val menu = listOfNotNull(
            Triple(if (pinned) "unpin" else "pin to favorites", R.drawable.ic_pin) { toggleFavorite(app) },
            Triple("app info", R.drawable.ic_info) { keepAllAppsOpen = showingAllApps; try { getSystemService(LauncherApps::class.java)?.startAppDetailsActivity(app.component, app.user, null, null) } catch (_: Exception) {}; Unit },
            if (!app.canUninstall) null else Triple("uninstall", R.drawable.ic_uninstall) { keepAllAppsOpen = showingAllApps; try { startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}")).putExtra(Intent.EXTRA_USER, app.user)) } catch (_: Exception) {}; Unit },
            Triple("set keyword", R.drawable.ic_keyword) { promptKeyword(app, currentKeyword) },
            Triple(if (isHidden) "show in search" else "hide from search", if (isHidden) R.drawable.ic_eye else R.drawable.ic_eye_off) {
                Prefs.setAppHidden(this, app.key, !isHidden)
                if (showingAllApps) { adapter.update(AppRepository.apps, "", Prefs.getHiddenApps(this)); updateScrubber() }
                else filterApps(searchInput.text.toString(), allowAutoLaunch = false)
            }
        )
        val items = shortcuts.map { AppShortcuts.label(it) } + menu.map { it.first }
        val icons = IntArray(shortcuts.size) { R.drawable.ic_shortcut } + menu.map { it.second }.toIntArray()
        val trailing = arrayOfNulls<String>(shortcuts.size) +
            menu.map { if (it.first == "set keyword") currentKeyword.ifEmpty { null } else null }.toTypedArray()
        // Usage stats only cover this profile
        val usage = if (screenTimeActive() && !app.otherProfile) ScreenTime.today[app.packageName]?.let { "${ScreenTime.format(it)} today" } else null
        val version = try { packageManager.getPackageInfo(app.packageName, 0).versionName } catch (_: Exception) { null }
        val details = listOfNotNull(app.packageName, version?.let { "version $it" }, usage).joinToString("\n")

        CyberDialog.options(this, title = app.label, items = items.toTypedArray(), icons = icons,
            subtitle = details, trailing = trailing) { picked ->
            if (picked < shortcuts.size) {
                val s = shortcuts[picked]
                if (!AppShortcuts.start(this, s.`package`, s.id, user = app.user)) Toast.makeText(this, "shortcut unavailable", Toast.LENGTH_SHORT).show()
                return@options
            }
            menu[picked - shortcuts.size].third()
        }
    }

    private fun promptKeyword(app: AppInfo, current: String) {
        CyberDialog.textInput(this,
            title = "keyword for ${app.label}",
            hint = "e.g. wa for whatsapp (empty = remove)",
            prefill = current,
            onSubmit = { keyword ->
                val owner = if (keyword.isEmpty()) null else Prefs.keywordOwner(this, keyword, app.key)
                if (owner != null) {
                    CyberDialog.confirm(this, title = "keyword in use",
                        message = "\"${keyword.lowercase()}\" is already used by ${AppRepository.labelFor(this, owner)}.\n\nmove it to ${app.label}?",
                        positiveText = "move", negativeText = "cancel",
                        onPositive = {
                            Prefs.setKeyword(this, owner, "")
                            Prefs.setKeyword(this, app.key, keyword)
                        })
                } else {
                    Prefs.setKeyword(this, app.key, keyword)
                }
            }
        )
    }


    private fun toggleFavorite(app: AppInfo) {
        if (Prefs.isFavorite(this, app.key)) {
            Prefs.unpinFavorite(this, app.key)
            bindFavorites()
            return
        }
        if (!Prefs.pinFavorite(this, app.key)) {
            Toast.makeText(this, "you can pin up to 5 favorites", Toast.LENGTH_SHORT).show()
            return
        }
        bindFavorites()
    }

    /**
     * Up to five pinned apps in a centered row under the search field, with no surrounding box.
     * Hidden when nothing is pinned and while all apps is open, so the list keeps the space.
     */
    private fun bindFavorites() {
        val keys = Prefs.getFavorites(this)
        val apps = if (!AppRepository.isLoaded && AppRepository.apps.isEmpty()) emptyList()
            else keys.mapNotNull { key -> AppRepository.apps.firstOrNull { it.key == key } }
        if (apps.isEmpty() || showingAllApps) {
            favoritesBox.visibility = View.GONE
            return
        }
        favoritesBox.visibility = View.VISIBLE
        favoritesRow.removeAllViews()
        val tf = FontManager.getTypeface(this)
        val m = FontManager.sizeMultiplier(this)
        val pal = Palette.of(this)
        val inflater = LayoutInflater.from(this)
        val showLabels = Prefs.showFavoriteLabels(this)
        for (app in apps) {
            val cell = inflater.inflate(R.layout.item_favorite, favoritesRow, false)
            val icon = cell.findViewById<ImageView>(R.id.appIcon)
            val name = cell.findViewById<TextView>(R.id.appName)
            icon.setImageDrawable(app.icon)
            IconStyle.apply(icon)
            name.text = app.label
            name.typeface = tf
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f * m)
            // Favourites launch apps, so they share the app list colour (red by default)
            name.setTextColor(pal.foreground)
            name.visibility = if (showLabels) View.VISIBLE else View.GONE
            cell.contentDescription = app.label
            cell.setOnClickListener { launchApp(app, icon) }
            cell.setOnLongClickListener { showAppOptions(app); true }
            HudPress.row(cell)
            favoritesRow.addView(cell)
        }
        sizeFavoriteCells(apps.size)
        Palette.applyTo(favoritesBox)
    }

    /** Prefer 72dp cells; shrink evenly if five (or the current count) would overflow a narrow screen. */
    private fun sizeFavoriteCells(count: Int) {
        if (count <= 0) return
        val max = dp(72f).toInt()
        fun apply() {
            val available = favoritesBox.width - favoritesBox.paddingLeft - favoritesBox.paddingRight
            val width = if (available <= 0) max else minOf(max, available / count)
            for (i in 0 until favoritesRow.childCount) {
                val child = favoritesRow.getChildAt(i)
                if (child.layoutParams.width != width) {
                    child.layoutParams = child.layoutParams.apply { this.width = width }
                }
            }
        }
        if (favoritesBox.width > 0) apply() else favoritesBox.post { apply() }
    }

    // --- Clock ---

    /**
     * Opens the phone's alarms. Some clock apps (Samsung) only accept SHOW_ALARMS from apps holding
     * SET_ALARM, and others don't handle it at all, so fall back to launching the clock app itself.
     */
    private fun openClock() {
        val showAlarms = Intent(AlarmClock.ACTION_SHOW_ALARMS)
        try { startActivity(showAlarms); return } catch (_: Exception) {}

        val handler = packageManager.resolveActivity(showAlarms, 0)?.activityInfo?.packageName
        val known = listOf("com.sec.android.app.clockpackage", "com.google.android.deskclock", "com.android.deskclock",
            "com.oneplus.deskclock", "com.coloros.alarmclock", "com.motorola.timeweatherwidget")
        val intent = (listOfNotNull(handler) + known).firstNotNullOfOrNull { packageManager.getLaunchIntentForPackage(it) }
            ?: AppRepository.apps.firstOrNull { it.labelLower == "clock" }?.let { packageManager.getLaunchIntentForPackage(it.packageName) }
        if (intent == null) { Toast.makeText(this, "no clock app found", Toast.LENGTH_SHORT).show(); return }
        try { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
    }

    // --- Screen time ---

    private fun screenTimeActive() = Prefs.showScreenTime(this) && ScreenTime.hasAccess(this)

    private fun refreshScreenTime() {
        val show = Prefs.showScreenTime(this)
        screenTimeText.visibility = if (show) View.VISIBLE else View.GONE
        updatePanes()
        if (!show) return
        if (!ScreenTime.hasAccess(this)) { screenTimeText.text = "tap to allow screen time"; return }
        if (ScreenTime.today.isEmpty()) screenTimeText.text = "screen time …"
        ScreenTime.refresh(this) {
            if (!isDestroyed) screenTimeText.text = "screen time ${ScreenTime.format(ScreenTime.totalToday)}"
        }
    }

    private fun onScreenTimeClick() {
        if (!ScreenTime.hasAccess(this)) { ScreenTime.openAccessSettings(this); return }
        val byApp = AppRepository.mainApps().associateBy { it.packageName }
        val top = ScreenTime.today.entries.filter { it.key in byApp }.sortedByDescending { it.value }.take(8)
        val wellbeing = ScreenTime.wellbeingIntent(this)
        val items = top.map { byApp.getValue(it.key).label } + listOfNotNull(wellbeing?.let { "open digital wellbeing" })
        val trailing = top.map { ScreenTime.format(it.value) }
        if (items.isEmpty()) return
        CyberDialog.options(this, title = "screen time today",
            subtitle = ScreenTime.format(ScreenTime.totalToday) + " total",
            items = items.toTypedArray(), trailing = trailing.toTypedArray<String?>()) { which ->
            // Tapping an app opens it; the last row opens Digital Wellbeing
            if (which < top.size) byApp[top[which].key]?.let { launchApp(it) }
            else wellbeing?.let { try { startActivity(it) } catch (_: Exception) {} }
        }
    }

    /**
     * The three nav slots share the row. A label is never clipped: the text steps down from the
     * button size (never below 8sp) so `[ ALL APPS ]` and `> SETTINGS` still fit.
     */
    private fun fitNavButton(tv: TextView) {
        val lp = tv.layoutParams
        if (lp is FrameLayout.LayoutParams) {
            lp.width = ViewGroup.LayoutParams.MATCH_PARENT
            lp.gravity = android.view.Gravity.CENTER
            tv.layoutParams = lp
        } else if (lp is LinearLayout.LayoutParams) {
            lp.width = 0
            lp.weight = 1f
            tv.layoutParams = lp
        }
        tv.gravity = android.view.Gravity.CENTER
        val max = ButtonChrome.labelSp(ActiveTheme.buttonSize).toInt().coerceAtLeast(8)
        TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(tv, 8, max, 1, TypedValue.COMPLEX_UNIT_SP)
    }

    /** Line icon left of a text button, sized to the text so the nav buttons match. */
    private fun setNavIcon(tv: TextView, res: Int?) {
        val d = res?.let { androidx.core.content.ContextCompat.getDrawable(this, it)?.mutate() }
        val size = (tv.textSize * 1.25f).toInt()
        d?.setBounds(0, 0, size, size)
        d?.setTint(tv.currentTextColor)
        tv.setCompoundDrawablesRelative(d, null, null, null)
    }

    /** The bottom nav buttons, shown as icon + text, icon only or text only, in the active button style. */
    private fun applyNavButtons() {
        val nav = Prefs.navStyle(this)
        fun apply(tv: TextView, label: String, icon: Int) {
            ButtonChrome.bind(tv, label, showText = nav != "icon")
            fitNavButton(tv)
            setNavIcon(tv, if (nav == "text") null else icon)
        }
        apply(allAppsBtn, if (showingAllApps) "close" else "all apps", if (showingAllApps) R.drawable.ic_close else R.drawable.ic_grid)
        if (::mediaToggle.isInitialized) apply(mediaToggle, "music", R.drawable.ic_music)
        apply(settingsBtn, "settings", R.drawable.ic_settings)
        navGroup.sync()
        findViewById<TextView>(R.id.addTodoLabel)?.let { label ->
            label.text = ButtonChrome.face(ActiveTheme.buttonStyle, "add task")
            label.typeface = ButtonChrome.typeface(this, ActiveTheme.buttonStyle)
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, ButtonChrome.labelSp(ActiveTheme.buttonSize))
            label.setTextColor(com.oni3xe.cybrlauncher.chromekit.theme.ThemeRole.COMMAND)
        }
    }

    /** All apps can be a grid; search results are always a list, so their numbers stay readable. */
    private fun applyAppListLayout() {
        val columns = if (showingAllApps && Prefs.allAppsGrid(this)) Prefs.allAppsColumns(this) else 0
        val current = appList.layoutManager
        if (columns > 0) {
            if (current is GridLayoutManager) current.spanCount = columns
            else appList.layoutManager = GridLayoutManager(this, columns)
        } else {
            val lm = (current as? LinearLayoutManager)?.takeIf { it !is GridLayoutManager }
                ?: LinearLayoutManager(this).also { appList.layoutManager = it }
            if (lm.reverseLayout) lm.reverseLayout = false
        }
        adapter.setGrid(columns > 0)
        adapter.setShowIcons(Prefs.showAppIcons(this))
    }

    /** Hides whatever the user turned off in settings, keeping the spacing right for what's left. */
    private fun applyHomeVisibility() {
        val clock = Prefs.showClock(this)
        val date = Prefs.showDate(this)
        fun shown(on: Boolean) = if (on) View.VISIBLE else View.GONE
        clockText.visibility = shown(clock)
        dateText.visibility = shown(date)
        ramText.visibility = shown(Prefs.showRam(this))
        // The date's bottom padding normally separates the header from the search bar
        val gap = dp(12f).toInt()
        headerGroup.setPadding(0, if (!clock && !date) gap else 0, 0, if (!date) gap else 0)
        (screenTimeText.layoutParams as ViewGroup.MarginLayoutParams).topMargin = if (date) dp(-14f).toInt() else 0
        updatePanes()
    }

    // --- Clock ---

    private fun updateRam() {
        ramText.text = try {
            val mi = ActivityManager.MemoryInfo()
            (getSystemService(ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(mi)
            // Used/total, the way storage and system monitors read; availMem includes what Android can reclaim
            "ram ${(mi.totalMem - mi.availMem) / (1024 * 1024)}/${mi.totalMem / (1024 * 1024)}mb"
        } catch (_: Exception) { "ram ---mb" }
    }

    private fun updateClock() {
        val use24 = Prefs.use24hClock(this)
        val fmt = clockFormat?.takeIf { clockIs24h == use24 }
            ?: SimpleDateFormat(if (use24) "HH:mm" else "h:mm a", Locale.getDefault()).also { clockFormat = it; clockIs24h = use24 }
        // A format keeps the timezone it was created with, and these live as long as the home screen
        val zone = TimeZone.getDefault()
        fmt.timeZone = zone
        dateFormat.timeZone = zone
        val now = Date()
        HeaderDividerHost.setClock(fmt.format(now), FontManager.clockSizeSp(this))
        dateText.text = dateFormat.format(now)
        fitClock()
    }

    /** The chosen clock size, made smaller only if the time wouldn't fit on one line. */
    private fun fitClock() {
        val dm = resources.displayMetrics
        val want = FontManager.clockSizeSp(this)
        val avail = (clockText.parent as View).width - clockText.paddingLeft - clockText.paddingRight
        var size = want
        val text = HeaderDividerHost.clockLabel()
        if (avail > 0) {
            val paint = TextPaint().apply { typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) }
            while (size > 20f) {
                paint.textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, size, dm)
                if (paint.measureText(text) <= avail) break
                size -= 2f
            }
        }
        HeaderDividerHost.setClock(text, size)
    }

    // --- Search ---

    /**
     * Ranking: label prefix → keyword prefix → word start → anywhere in label → anywhere in keyword.
     * "starts with" mode only allows the first two. With "keyword replaces app name" on, an app that has
     * a keyword matches on the keyword only.
     */
    private fun rank(app: AppInfo, q: String, keyword: String?, fromStart: Boolean, keywordOnly: Boolean): Int? {
        // "keyword replaces app name": an app with a keyword is found by its keyword alone
        if (keywordOnly && keyword != null) return when {
            keyword.startsWith(q) -> 0
            fromStart -> null
            keyword.contains(q) -> 3
            else -> null
        }
        val label = app.labelLower
        return when {
            label.startsWith(q) -> 0
            keyword?.startsWith(q) == true -> 1
            fromStart -> null
            label.contains(" $q") -> 2
            label.contains(q) -> 3
            keyword?.contains(q) == true -> 4
            else -> null
        }
    }

    private fun searchApps(q: String, hidden: Set<String>, keywords: Map<String, String>): List<AppInfo> {
        val fromStart = Prefs.searchFromStart(this)
        val keywordOnly = Prefs.keywordReplacesName(this)
        return AppRepository.apps.mapNotNull { app ->
            if (app.key in hidden) null
            else rank(app, q, keywords[app.key], fromStart, keywordOnly)?.let { app to it }
        }.sortedBy { it.second }.map { it.first }
    }

    /** The icon of a visible result row, for the launch animation. */
    private fun rowIcon(position: Int) = (appList.findViewHolderForAdapterPosition(position) as? AppAdapter.VH)?.icon

    private fun filterApps(raw: String, allowAutoLaunch: Boolean = true) {
        cancelAutoLaunch()
        val q = raw.trim().lowercase()
        updateCompact()
        clearBtn.visibility = if (raw.isNotEmpty()) View.VISIBLE else View.GONE

        if (q.isNotEmpty() && showingAllApps) setAllAppsMode(false)
        if (q.isEmpty()) {
            bestMatch = null
            if (showingAllApps) { adapter.update(AppRepository.apps, "", Prefs.getHiddenApps(this)); updateScrubber() }
            else showResults(Results.IDLE)
            return
        }

        val apps = AppRepository.apps
        val hidden = Prefs.getHiddenApps(this)
        val keywords = Prefs.getKeywords(this)

        // Exact keyword wins outright
        val keywordMatch = apps.firstOrNull { it.key !in hidden && keywords[it.key] == q }
        if (keywordMatch != null) { showAutoLaunch(keywordMatch, allowAutoLaunch); return }

        val matches = searchApps(q, hidden, keywords)

        // "w2" opens the 2nd result for "w". Only when "w2" itself matches nothing, so an app with a
        // number in its name ("fifa 23") can still be typed out.
        if (matches.isEmpty() && q.length > 1 && q.last() in '1'..'9') {
            val base = q.dropLast(1).trimEnd()
            val results = searchApps(base, hidden, keywords)
            val target = results.getOrNull(q.last() - '1')
            if (target != null) {
                bestMatch = target
                adapter.update(results, base, hidden)
                showResults(Results.LIST)
                if (allowAutoLaunch) launchApp(target, rowIcon(q.last() - '1'))
                return
            }
        }

        when (matches.size) {
            0 -> { bestMatch = null; showResults(Results.NO_MATCH) }
            1 -> showAutoLaunch(matches[0], allowAutoLaunch)
            else -> {
                bestMatch = matches[0]
                adapter.update(matches, q, hidden)
                appList.scrollToPosition(0)
                showResults(Results.LIST)
            }
        }
    }

    private fun showAutoLaunch(app: AppInfo, allowAutoLaunch: Boolean) {
        bestMatch = app
        autoLaunchIcon.setImageDrawable(app.icon)
        IconStyle.apply(autoLaunchIcon)
        autoLaunchName.text = app.label
        showResults(Results.AUTO)
        if (allowAutoLaunch && !launchCooldown) scheduleAutoLaunch(app)
    }

    private fun showResults(state: Results) {
        val prev = results
        results = state
        if (state != Results.LIST) adapter.update(emptyList(), "")
        setAppListShown(state == Results.IDLE || state == Results.LIST)
        noMatch.visibility = if (state == Results.NO_MATCH) View.VISIBLE else View.GONE
        autoLaunchBar.visibility = if (state == Results.AUTO) View.VISIBLE else View.GONE
        if (state == Results.AUTO && prev != Results.AUTO) {
            autoLaunchBar.alpha = 0f
            autoLaunchBar.animate().alpha(1f).setDuration(120).start()
        }
        if (!Prefs.homeTipShown(this)) homeTipView.visibility = if (homeTipWanted(state)) View.VISIBLE else View.GONE
    }

    private fun scheduleAutoLaunch(app: AppInfo) {
        val r = Runnable { launchApp(app, autoLaunchIcon) }
        autoLaunchRunnable = r
        handler.postDelayed(r, Prefs.autoDelay(this))
    }

    private fun cancelAutoLaunch() { autoLaunchRunnable?.let { handler.removeCallbacks(it) }; autoLaunchRunnable = null }

    private fun launchApp(app: AppInfo, source: View? = null) {
        cancelAutoLaunch()
        if (launchCooldown) return
        // Our own entry in the list, shown when the settings button is hidden
        if (app.packageName == packageName) { openSettingsTask(); return }
        keepAllAppsOpen = false
        // Reveal the app from the icon that was tapped
        val opts = source?.takeIf { it.isShown && it.width > 0 }?.let {
            ActivityOptions.makeClipRevealAnimation(it, 0, 0, it.width, it.height).toBundle()
        }
        // Block a second launch from keystrokes that arrive while this one opens.
        // The search text is cleared in onStop, once the app covers the screen.
        launchCooldown = true
        try {
            // Opens this exact icon, in its own profile (a package's launch intent can only reach one icon)
            getSystemService(LauncherApps::class.java).startMainActivity(app.component, app.user, null, opts)
        } catch (_: Exception) {
            launchCooldown = false
            Toast.makeText(this, "can't open ${app.label}", Toast.LENGTH_SHORT).show()
            AppRepository.reload(this)
            return
        }
        handler.postDelayed({ launchCooldown = false }, 600)
    }

    // --- All apps ---

    /** The home layout root (not the glitch overlay): All Apps is a mode of it, so it slides as one screen. */
    private val homeRoot: View? get() = findViewById<ViewGroup>(android.R.id.content)?.getChildAt(0)

    override fun openAllApps() {
        val wasShowing = showingAllApps
        setAllAppsMode(true)
        if (searchInput.text.isNotEmpty()) searchInput.text.clear()
        adapter.update(AppRepository.apps, "", Prefs.getHiddenApps(this))
        appList.scrollToPosition(0)
        updateScrubber()
        hideKeyboard()
        // The settings slide (same system spec, duration, easing and reduced-motion rule)
        if (!wasShowing && started) homeRoot?.let { SlideTransition.play(it, SlideTransition.Kind.OPEN) }
    }

    /** The list and its frame go together, so a hidden list doesn't keep its share of the space. */
    private fun setAppListShown(shown: Boolean) {
        val v = if (shown) View.VISIBLE else View.GONE
        appList.visibility = v; appListFrame.visibility = v
    }

    /** A-Z strip: all apps only, when turned on in settings and the list is long enough to need it. */
    private fun updateScrubber() {
        val items = adapter.items
        val wanted = showingAllApps && Prefs.showAlphabetScrubber(this) && items.size > 20
        if (wanted) scrubber.setLabels(items.map { it.label })
        scrubber.visibility = if (wanted && scrubber.hasLetters) View.VISIBLE else View.GONE
    }

    private fun closeAllApps() {
        setAllAppsMode(false)
        if (searchInput.text.isNotEmpty()) searchInput.text.clear() else showResults(Results.IDLE)
        if (Prefs.autoKeyboard(this)) showKeyboard()
        // Slides back like leaving a settings page; not while stopped (onRestart's reset happens off screen)
        if (started) homeRoot?.let { SlideTransition.play(it, SlideTransition.Kind.CLOSE) }
    }

    private fun setAllAppsMode(on: Boolean) {
        showingAllApps = on
        if (!on) scrubber.visibility = View.GONE
        updateCompact()
        applyNavButtons()
        applyAppListLayout()
        bindFavorites()
        if (on) {
            results = Results.LIST
            setAppListShown(true)
            noMatch.visibility = View.GONE
            autoLaunchBar.visibility = View.GONE
            homeTipView.visibility = View.GONE
            cancelAutoLaunch()
        }
    }

    // --- Keyboard ---

    private fun hideKeyboard() {
        WindowCompat.getInsetsController(window, searchInput).hide(WindowInsetsCompat.Type.ime())
        searchInput.clearFocus()
    }

    private fun showKeyboard() {
        searchInput.requestFocus()
        searchInput.post {
            if (hasWindowFocus() && !showingAllApps) WindowCompat.getInsetsController(window, searchInput).show(WindowInsetsCompat.Type.ime())
        }
    }

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics)

    companion object {
        private const val KEYBOARD_MIN_DOCKED_DP = 100f
        private const val FLOATING_KEYBOARD_DP = 345f
        // Same inset as the search slot / todo field; the panel's 1dp stroke lines up with those boxes
        private const val FRAME_INSET_DP = 20f
        private const val PANEL_CHAMFER_DP = LauncherThemes.PANEL_CHAMFER_DP
        // The shared todo + nav frame (and the nav's own frame in landscape): the 6dp double cut
        private const val FOOTER_CHAMFER_DP = com.oni3xe.cybrlauncher.chromekit.Tokens.Shape.CHAMFER_DP
        // Its stroke distance from the bottom
        private const val FRAME_BOTTOM_DP = 8f
        /** Gap above the now-playing panel below the pinned apps (as in the layout). */
        private const val MEDIA_TOP_DP = 6f
        private const val PANEL_ANIM_MS = 220L
    }
}
