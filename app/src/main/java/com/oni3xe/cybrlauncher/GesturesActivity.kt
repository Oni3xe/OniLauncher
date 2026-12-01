package com.oni3xe.cybrlauncher

import com.oni3xe.cybrlauncher.chromekit.theme.ActiveTheme
import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.ContactsContract
import android.provider.Settings
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.TextView
import com.oni3xe.cybrlauncher.chromekit.HudAction
import com.oni3xe.cybrlauncher.chromekit.HudActionBar
import com.oni3xe.cybrlauncher.chromekit.HudPress
import com.oni3xe.cybrlauncher.chromekit.HudToast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

class GesturesActivity : AppCompatActivity(), TokensOnlyScreen {

    private val screenFrame = ChamferedFrame()
    private val stateViews = mutableMapOf<Prefs.Gesture, TextView>()
    private var pendingGesture: Prefs.Gesture? = null

    private val contactPicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val g = pendingGesture ?: return@registerForActivityResult
        val uri = result.data?.data ?: return@registerForActivityResult
        // The picker grants one-time read access to the chosen number - no contacts permission needed
        val cols = arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
        val picked = try {
            contentResolver.query(uri, cols, null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) to (c.getString(1) ?: c.getString(0)) else null
            }
        } catch (_: Exception) { null }
        if (picked == null) { toast("couldn't read that contact", error = true); return@registerForActivityResult }
        save(g, GestureActions.call(picked.first, picked.second.lowercase()))
        if (checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            CyberDialog.confirm(this, title = "call directly?",
                message = "allow phone calls so the gesture calls straight away.\n\nwithout it, the dialer opens with the number filled in.",
                positiveText = "allow", negativeText = "use dialer",
                onPositive = { callPermission.launch(Manifest.permission.CALL_PHONE) })
        }
    }

    private val callPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The contact picker can outlive this activity (rotation, process death); keep which gesture it is for
        pendingGesture = savedInstanceState?.getString(STATE_PENDING_GESTURE)
            ?.let { name -> Prefs.Gesture.values().firstOrNull { it.name == name } }
        Palette.applyWindow(this)
        setContentView(R.layout.activity_gestures)
        HeaderDividerHost.bindHeader(findViewById(R.id.headerBar), "// SETTINGS", "GESTURES")
        HudScreen.frame(findViewById(R.id.gesturesScreen), screenFrame)
        findViewById<HudActionBar>(R.id.gesturesBar).setActions(
            listOf(HudAction("back") { HeaderDividerHost.pulseHeader(); finish() }))
        AppRepository.init(this)

        val rows = findViewById<LinearLayout>(R.id.gestureRows)
        HudScreen.panel(rows)
        Prefs.Gesture.values().forEachIndexed { i, g ->
            if (i > 0) rows.addView(HudScreen.divider(this))
            val row = LayoutInflater.from(this).inflate(R.layout.item_hud_row, rows, false)
            row.findViewById<TextView>(R.id.rowLabel).text = g.title
            stateViews[g] = row.findViewById<TextView>(R.id.rowState).apply {
                maxWidth = (resources.displayMetrics.widthPixels * 0.45f).toInt()
            }
            row.setOnClickListener { HeaderDividerHost.pulseHeader(); pickAction(g) }
            HudPress.row(row)
            rows.addView(row)
        }
        // Layout colours (@color/cybr_*) in the active theme
        Palette.applyTokens(findViewById(android.R.id.content))
    }

    /** The theme this screen was drawn in; a change made in Settings recreates it on return. */
    private var themeVersion = -1

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        pendingGesture?.let { outState.putString(STATE_PENDING_GESTURE, it.name) }
    }

    override fun onResume() {
        super.onResume()
        ActiveTheme.load(this)
        if (themeVersion != -1 && themeVersion != ActiveTheme.version) { recreate(); return }
        themeVersion = ActiveTheme.version
        HeaderDividerHost.resumeHeader(findViewById(R.id.headerBar))
        refresh()
    }

    private fun refresh() {
        stateViews.forEach { (g, tv) ->
            val code = Prefs.gesture(this, g)
            tv.text = when {
                code == GestureActions.LOCK && !LockAccessibilityService.isEnabled(this) -> "[lock · needs access]"
                else -> "[${GestureActions.label(this, code).lowercase()}]"
            }
        }
        // chromekit 1.1: tokens only (never the user palette or font), like Settings
        HudScreen.refresh(this, screenFrame)
    }

    private fun save(g: Prefs.Gesture, code: String) {
        Prefs.setGesture(this, g, code)
        refresh()
    }

    // --- Action picker ---

    private fun pickAction(g: Prefs.Gesture) {
        val choices = mutableListOf<Pair<String, () -> Unit>>()
        val icons = mutableListOf<Int>()
        fun add(label: String, icon: Int, action: () -> Unit) { choices += label to action; icons += icon }
        fun simple(code: String) = add(GestureActions.label(this, code), GestureActions.icon(code)) { save(g, code) }

        simple("")
        add("lock screen", R.drawable.ic_lock) {
            save(g, GestureActions.LOCK)
            if (LockAccessibilityService.isSupported && !LockAccessibilityService.isEnabled(this)) promptAccessibility()
        }
        add("open app…", R.drawable.ic_app) { pickApp(AppRepository.apps) { save(g, GestureActions.app(it.key)) } }
        add("call contact…", R.drawable.ic_call) { pendingGesture = g; pickContact() }
        add("app shortcut…", R.drawable.ic_shortcut) { pickAppShortcut(g) }
        if (Prefs.pinnedShortcuts(this).isNotEmpty()) add("saved shortcuts…", R.drawable.ic_shortcut) { pickPinned(g) }
        add("app screen…", R.drawable.ic_activity) { pickApp(AppRepository.mainApps()) { pickActivity(g, it) } }
        listOf(GestureActions.FLASHLIGHT, GestureActions.CAMERA, GestureActions.PLAY_PAUSE, GestureActions.NEXT_TRACK,
            GestureActions.NOTIFICATIONS, GestureActions.QUICK_SETTINGS, GestureActions.ALL_APPS).forEach { simple(it) }

        CyberDialog.options(this, title = g.title, subtitle = "now: " + GestureActions.label(this, Prefs.gesture(this, g)).lowercase(),
            items = choices.map { it.first }.toTypedArray(), icons = icons.toIntArray()) { choices[it].second() }
    }

    private fun pickApp(apps: List<AppInfo>, onPick: (AppInfo) -> Unit) =
        CyberDialog.appList(this, "choose app", apps, onTap = onPick)

    private fun pickContact() {
        try { contactPicker.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)) }
        catch (_: Exception) { toast("no contacts app found", error = true) }
    }

    private fun pickAppShortcut(g: Prefs.Gesture) {
        if (!AppShortcuts.available(this)) {
            CyberDialog.confirm(this, title = "app shortcuts",
                message = "android only lets the default launcher use app shortcuts.\n\nset OniLauncher as your default launcher first.",
                positiveText = "open settings", negativeText = "cancel",
                onPositive = { DefaultLauncher.openHomeSettings(this) })
            return
        }
        // Shortcut gestures are saved without a profile, so only personal apps are offered
        pickApp(AppRepository.mainApps()) { app ->
            val shortcuts = AppShortcuts.forPackage(this, app.packageName)
            if (shortcuts.isEmpty()) { toast("${app.label} has no shortcuts"); return@pickApp }
            CyberDialog.options(this, title = app.label, subtitle = "app shortcuts",
                items = shortcuts.map { AppShortcuts.label(it) }.toTypedArray(),
                icons = IntArray(shortcuts.size) { R.drawable.ic_shortcut }) { i ->
                val s = shortcuts[i]
                save(g, GestureActions.shortcut(SavedShortcut(s.`package`, s.id, AppShortcuts.label(s))))
            }
        }
    }

    private fun pickPinned(g: Prefs.Gesture) {
        val pinned = Prefs.pinnedShortcuts(this)
        CyberDialog.options(this, title = "saved shortcuts", subtitle = "added from other apps",
            items = (pinned.map { it.label } + "remove a saved shortcut…").toTypedArray(),
            icons = IntArray(pinned.size) { R.drawable.ic_shortcut } + R.drawable.ic_close,
            trailing = (pinned.map { AppRepository.labelFor(this, it.pkg).lowercase() as String? } + null).toTypedArray()
        ) { i ->
            if (i == pinned.size) { removePinned(); return@options }
            save(g, GestureActions.shortcut(pinned[i]))
        }
    }

    private fun removePinned() {
        val pinned = Prefs.pinnedShortcuts(this)
        CyberDialog.options(this, title = "remove saved shortcut", subtitle = "gestures already using it keep working",
            items = pinned.map { it.label }.toTypedArray(),
            icons = IntArray(pinned.size) { R.drawable.ic_close },
            trailing = pinned.map { AppRepository.labelFor(this, it.pkg).lowercase() as String? }.toTypedArray()
        ) { i ->
            val name = pinned[i].label
            CyberDialog.confirm(this, title = "remove shortcut", message = "remove \"$name\" from saved shortcuts?",
                positiveText = "remove", negativeText = "cancel",
                onPositive = {
                    Prefs.removePinnedShortcut(this, pinned[i])
                    toast("removed $name")
                    refresh()
                })
        }
    }

    /** Activity Launcher style: every screen an app lets other apps open directly. */
    private fun pickActivity(g: Prefs.Gesture, app: AppInfo) {
        @Suppress("DEPRECATION")
        val activities = try {
            packageManager.getPackageInfo(app.packageName, PackageManager.GET_ACTIVITIES).activities
                ?.filter { it.exported && it.enabled } ?: emptyList()
        } catch (_: Exception) { emptyList() }
        if (activities.isEmpty()) { toast("${app.label} has no screens to open"); return }

        val entries = activities.map { ai ->
            val short = ai.name.substringAfterLast('.')
            val label = ai.loadLabel(packageManager).toString().takeIf { it.isNotBlank() && it != app.label } ?: short
            Triple(label.lowercase(), short, ComponentName(ai.packageName, ai.name))
        }.distinctBy { it.third }.sortedBy { it.first }

        CyberDialog.options(this, title = app.label, subtitle = "${entries.size} screens · some may need extra data and fail to open",
            items = entries.map { it.first }.toTypedArray(),
            icons = IntArray(entries.size) { R.drawable.ic_activity },
            trailing = entries.map { if (it.first == it.second.lowercase()) null else it.second }.toTypedArray()
        ) { i -> save(g, GestureActions.activity(entries[i].third, entries[i].first)) }
    }

    private fun promptAccessibility() {
        CyberDialog.confirm(this, title = "enable screen lock",
            message = "to lock the screen with a gesture, OniLauncher needs accessibility permission.\n\nonly the lock action is used - no data is read or collected.",
            positiveText = "open settings", negativeText = "later",
            onPositive = { SpecialAccess.open(this, Settings.ACTION_ACCESSIBILITY_SETTINGS) })
    }

    private fun toast(message: String, error: Boolean = false) =
        HudToast.show(this, message, error, findViewById(R.id.gesturesBar))

    private companion object {
        const val STATE_PENDING_GESTURE = "pending_gesture"
    }
}
