package com.oni3xe.cybrlauncher

import com.oni3xe.cybrlauncher.chromekit.theme.ActiveTheme
import com.oni3xe.cybrlauncher.chromekit.theme.ThemeColor
import com.oni3xe.cybrlauncher.chromekit.theme.ThemeRole
import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.InputType
import android.text.TextWatcher
import android.text.Editable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.oni3xe.cybrlauncher.chromekit.HudActionRow
import com.oni3xe.cybrlauncher.chromekit.HudButton
import com.oni3xe.cybrlauncher.chromekit.HudPress
import com.oni3xe.cybrlauncher.chromekit.HudPressDrawable
import com.oni3xe.cybrlauncher.chromekit.Tokens

/**
 * Every dialog in the app. All share the chromekit dialog chrome: black fill, 1dp red frame with
 * the 6dp chamfer (top-start + bottom-end), `// TITLE` header, body in `text`, red.deep dividers, one end-aligned
 * row of [HudButton]s, and the shared press state on every row.
 */
object CyberDialog {

    /** Dialogs from Settings / Gestures ([TokensOnlyScreen]) use token colours, never the user palette. */
    private fun pal(ctx: Context) = if (tokensOnly(ctx)) HudScreen.DIALOG_COLORS else Palette.of(ctx)

    private fun tokensOnly(ctx: Context): Boolean {
        var c: Context? = ctx
        repeat(4) {
            if (c is TokensOnlyScreen) return true
            c = (c as? android.content.ContextWrapper)?.baseContext ?: return false
        }
        return false
    }

    private fun dp(ctx: Context, v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), ctx.resources.displayMetrics).toInt()

    /** The user's font, except in [TokensOnlyScreen] dialogs: bundled Rajdhani SemiBold (chromekit UI font). */
    private fun tf(ctx: Context): Typeface =
        if (tokensOnly(ctx)) (try { ctx.resources.getFont(R.font.rajdhani_semibold) } catch (_: Exception) { null } ?: FontManager.getTypeface(ctx))
        else FontManager.getTypeface(ctx)

    private fun sizeMult(ctx: Context): Float = if (tokensOnly(ctx)) 1f else FontManager.sizeMultiplier(ctx)

    /** Sets the dialog font at [sp] scaled by the font size setting, and remembers [sp] for [refont]. */
    private fun TextView.font(ctx: Context, sp: Float) {
        setTag(R.id.tag_dialog_sp, sp)
        // Rajdhani reads small at the old mono sizes: tokens-only dialogs step up to the type scale
        textSize = if (tokensOnly(ctx)) tokenSp(sp) else sp * sizeMult(ctx)
        typeface = tf(ctx)
    }

    /** Re-applies the current font and size to an open dialog after the font settings change. */
    private fun refont(ctx: Context, v: View) {
        if (v is TextView) (v.getTag(R.id.tag_dialog_sp) as? Float)?.let { v.font(ctx, it) }
        if (v is ViewGroup) for (i in 0 until v.childCount) refont(ctx, v.getChildAt(i))
    }

    /** Scrolls [child] once it's taller than [maxFraction] of the screen, so long text can't push the buttons off. */
    private fun scrollable(ctx: Context, child: View, maxFraction: Float = 0.5f) = object : android.widget.ScrollView(ctx) {
        override fun onMeasure(widthSpec: Int, heightSpec: Int) {
            val max = (resources.displayMetrics.heightPixels * maxFraction).toInt()
            super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST))
        }
    }.apply {
        overScrollMode = View.OVER_SCROLL_NEVER
        isScrollbarFadingEnabled = false
        scrollBarStyle = View.SCROLLBARS_INSIDE_OVERLAY
        addView(child)
    }

    /** Message with up to three buttons, left to right: [negativeText], [neutralText], [positiveText]. */
    fun confirm(ctx: Context, title: String? = null, message: String, positiveText: String,
                negativeText: String? = null, onPositive: () -> Unit, onNegative: (() -> Unit)? = null,
                onDismiss: (() -> Unit)? = null, neutralText: String? = null, onNeutral: (() -> Unit)? = null) {
        val dialog = newDialog(ctx)
        // Fires for any close: button, back, or tapping outside
        if (onDismiss != null) dialog.setOnDismissListener { onDismiss() }
        val root = frame(ctx)
        if (title != null) { root.addView(title(ctx, title)); root.addView(divider(ctx)) }
        root.addView(scrollable(ctx, TextView(ctx).apply {
            text = message; setTextColor(pal(ctx).text); font(ctx, 13f)
            setPadding(dp(ctx, 20), dp(ctx, 16), dp(ctx, 20), dp(ctx, 16)); setLineSpacing(dp(ctx, 4).toFloat(), 1f)
        }))
        root.addView(divider(ctx))
        val buttons = mutableListOf<Pair<String, () -> Unit>>()
        if (negativeText != null) buttons += negativeText to { dialog.dismiss(); onNegative?.invoke(); Unit }
        if (neutralText != null) buttons += neutralText to { dialog.dismiss(); onNeutral?.invoke(); Unit }
        buttons += positiveText to { dialog.dismiss(); onPositive() }
        // Destructive confirms read [ ! LABEL ]
        root.addView(buttonRow(ctx, buttons, destructive = setOf(positiveText).filter { it in DESTRUCTIVE }.toSet()))
        show(dialog, root, 300)
    }

    /**
     * Menu. [icons] (drawable ids, same length as [items]) are drawn in a fixed-width column so
     * labels line up; [trailing] shows a dim value on the right of a row (e.g. usage time).
     */
    fun options(ctx: Context, title: String? = null, items: Array<String>, icons: IntArray? = null,
                subtitle: String? = null, trailing: Array<String?>? = null,
                iconDrawables: List<android.graphics.drawable.Drawable?>? = null, onSelect: (Int) -> Unit) {
        val dialog = newDialog(ctx)
        val root = frame(ctx)
        if (title != null) { root.addView(title(ctx, title, subtitle)); root.addView(divider(ctx)) }
        root.addView(list(ctx, items.mapIndexed { i, label ->
            row(ctx, icons?.getOrNull(i), pal(ctx).option, label, pal(ctx).option, trailing?.getOrNull(i),
                iconDrawables?.getOrNull(i)) { dialog.dismiss(); onSelect(i) }
        }))
        show(dialog, root, 290)
    }

    /**
     * A row in [toggleMenu]. With [isOn] it's a toggle: tapping it calls [onClick] and redraws its
     * [on] / [off] in place, the dialog stays open. Without, it's a link (→) that closes the dialog first.
     */
    class MenuRow(val label: String, val icon: Int? = null, val drawable: android.graphics.drawable.Drawable? = null,
                  val isOn: (() -> Boolean)? = null, val onClick: () -> Unit)

    /** A menu of toggles and links, like a settings page in a box. */
    fun toggleMenu(ctx: Context, title: String, subtitle: String? = null, rows: List<MenuRow>) {
        val dialog = newDialog(ctx)
        val root = frame(ctx)
        root.addView(title(ctx, title, subtitle)); root.addView(divider(ctx))
        root.addView(list(ctx, rows.map { r ->
            val isOn = r.isOn
            lateinit var view: LinearLayout
            fun paint() {
                if (isOn == null) return
                val on = isOn()
                (view.getChildAt(view.childCount - 1) as TextView).apply {
                    // chromekit toggle: [x] in cyan when on, [ ] in red.dim when off
                    text = if (on) "[x]" else "[ ]"
                    HudPress.setRestingTextColor(this, if (on) ThemeRole.SELECTED else ThemeColor.RED_DIM)
                }
                view.contentDescription = "${r.label}, ${if (on) "on" else "off"}"
            }
            view = row(ctx, r.icon, pal(ctx).option, r.label, pal(ctx).option, if (isOn == null) "→" else "", r.drawable) {
                if (isOn == null) { dialog.dismiss(); r.onClick() } else { r.onClick(); paint() }
            }
            paint()
            view
        }))
        show(dialog, root, 300)
    }

    /** An on/off switch shown on the right of a dialog's title (e.g. "bold" in the font picker). */
    class TitleToggle(val label: String, val isOn: () -> Boolean, val onToggle: () -> Unit)

    /** A row of small buttons under a dialog's title for a related setting, e.g. font size in the font picker. */
    class Segmented(val label: String, val options: Array<String>, val selected: () -> Int, val onSelect: (Int) -> Unit)

    /** Options list that marks the current value - used for every multi-value setting. */
    fun singleChoice(ctx: Context, title: String, items: Array<String>, checkedIndex: Int,
                     toggle: TitleToggle? = null, segmented: Segmented? = null, onSelect: (Int) -> Unit) {
        val dialog = newDialog(ctx)
        val root = frame(ctx)
        root.addView(if (toggle == null) title(ctx, title) else titleWithToggle(ctx, title, toggle)); root.addView(divider(ctx))
        if (segmented != null) { root.addView(segmentedRow(ctx, segmented)); root.addView(divider(ctx)) }
        root.addView(list(ctx, items.mapIndexed { i, label ->
            val checked = i == checkedIndex
            // Selected: cyan on cyan.deep (solid red only ever means pressed)
            row(ctx, if (checked) R.drawable.ic_radio_on else R.drawable.ic_radio_off,
                if (checked) ThemeRole.SELECTED else pal(ctx).muted, label, if (checked) ThemeRole.SELECTED else pal(ctx).option) { dialog.dismiss(); onSelect(i) }
                .also { (it.background as? HudPressDrawable)?.selected = checked }
        }))
        show(dialog, root, 290)
    }

    /**
     * Rows separated by dividers; scrolls when there are more than fit on screen. A long list has to
     * look scrollable: it ends halfway through a row, fades out at the bottom and keeps a scroll bar
     * showing. Without these, people took the rows on screen for the whole list.
     */
    private fun list(ctx: Context, rows: List<View>): View {
        val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        rows.forEachIndexed { i, r -> if (i > 0) col.addView(divider(ctx)); col.addView(r) }
        if (rows.size <= 7) return col
        val rowHeight = dp(ctx, 49)
        val maxHeight = (ctx.resources.displayMetrics.heightPixels * 0.55f).toInt()
        val wholeRows = ((maxHeight - rowHeight / 2) / rowHeight).coerceAtLeast(1)
        return android.widget.ScrollView(ctx).apply {
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                minOf(rows.size * rowHeight, wholeRows * rowHeight + rowHeight / 2))
            isVerticalScrollBarEnabled = true
            isScrollbarFadingEnabled = false
            scrollBarStyle = View.SCROLLBARS_INSIDE_OVERLAY
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                verticalScrollbarThumbDrawable = GradientDrawable().apply { setColor(pal(ctx).muted); setSize(dp(ctx, 3), dp(ctx, 24)) }
                verticalScrollbarTrackDrawable = GradientDrawable().apply { setColor(pal(ctx).border); setSize(dp(ctx, 3), dp(ctx, 24)) }
            }
            isVerticalFadingEdgeEnabled = true
            setFadingEdgeLength(dp(ctx, 40))
            addView(col)
        }
    }

    private fun row(ctx: Context, icon: Int?, iconTint: Int, label: String, labelColor: Int,
                    trailing: String? = null, drawable: android.graphics.drawable.Drawable? = null,
                    onClick: () -> Unit) = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(ctx, 48)
        setPadding(dp(ctx, 20), dp(ctx, 12), dp(ctx, 20), dp(ctx, 12))
        // An icon may be a resource id or a Drawable
        if (icon != null || drawable != null) addView(android.widget.ImageView(ctx).apply {
            if (drawable != null) setImageDrawable(drawable) else setImageResource(icon!!)
            imageTintList = ColorStateList.valueOf(iconTint)
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 18), dp(ctx, 18)).apply { marginEnd = dp(ctx, 16) }
        })
        addView(TextView(ctx).apply {
            text = label; setTextColor(labelColor); font(ctx, 13f)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        if (trailing != null) addView(TextView(ctx).apply {
            text = trailing; setTextColor(pal(ctx).muted); font(ctx, 12f)
            setPadding(dp(ctx, 12), 0, 0, 0)
        })
        pressable(this, onClick)
    }

    /**
     * Step slider dialog for auto-launch delay.
     */
    fun stepSlider(ctx: Context, title: String, steps: LongArray, currentValue: Long, onSelect: (Long) -> Unit) {
        val dialog = newDialog(ctx)
        val root = frame(ctx)
        root.addView(title(ctx, title)); root.addView(divider(ctx))

        // Nearest step, so a stored value that isn't a step doesn't snap to 0
        val currentIdx = steps.indices.minByOrNull { kotlin.math.abs(steps[it] - currentValue) } ?: 0

        val valueText = TextView(ctx).apply {
            font(ctx, 24f); gravity = Gravity.CENTER
            setPadding(dp(ctx, 20), dp(ctx, 20), dp(ctx, 20), dp(ctx, 8))
        }
        fun showValue(v: Long) {
            valueText.text = "${v}ms"
            valueText.setTextColor(if (v == 404L) pal(ctx).accent else pal(ctx).foreground)
        }
        showValue(steps[currentIdx])
        root.addView(valueText)

        val labelsRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            setPadding(dp(ctx, 20), 0, dp(ctx, 20), dp(ctx, 4))
        }
        steps.forEach { v ->
            labelsRow.addView(TextView(ctx).apply {
                text = "$v"; setTextColor(pal(ctx).muted); font(ctx, 9f)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
        }
        root.addView(labelsRow)

        val seekBar = SeekBar(ctx).apply {
            max = steps.size - 1; progress = currentIdx
            setPadding(dp(ctx, 24), dp(ctx, 8), dp(ctx, 24), dp(ctx, 16))
            progressTintList = ColorStateList.valueOf(ThemeColor.CYAN)
            progressBackgroundTintList = ColorStateList.valueOf(ThemeColor.RED_DEEP)
            thumbTintList = ColorStateList.valueOf(ThemeColor.CYAN_BRIGHT)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) = showValue(steps[progress])
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        root.addView(seekBar)
        root.addView(divider(ctx))
        root.addView(buttonRow(ctx, listOf(
            "cancel" to { dialog.dismiss() },
            "set" to { dialog.dismiss(); onSelect(steps[seekBar.progress]) }
        )))
        show(dialog, root, 300)
    }

    /** 0–100 slider with a live preview callback, used for wallpaper opacity and blur. */
    fun percentSlider(
        ctx: Context,
        title: String,
        current: Int,
        onChange: (Int) -> Unit = {},
        onDone: (Int) -> Unit,
    ) {
        val dialog = newDialog(ctx)
        val root = frame(ctx)
        root.addView(title(ctx, title)); root.addView(divider(ctx))

        val start = current.coerceIn(0, 100)
        val valueText = TextView(ctx).apply {
            font(ctx, 24f); gravity = Gravity.CENTER
            setPadding(dp(ctx, 20), dp(ctx, 20), dp(ctx, 20), dp(ctx, 8))
        }
        fun showValue(v: Int) {
            valueText.text = "$v%"
            valueText.setTextColor(pal(ctx).foreground)
        }
        showValue(start)
        root.addView(valueText)

        val seekBar = SeekBar(ctx).apply {
            max = 100; progress = start
            setPadding(dp(ctx, 24), dp(ctx, 8), dp(ctx, 24), dp(ctx, 16))
            progressTintList = ColorStateList.valueOf(ThemeColor.CYAN)
            progressBackgroundTintList = ColorStateList.valueOf(ThemeColor.RED_DEEP)
            thumbTintList = ColorStateList.valueOf(ThemeColor.CYAN_BRIGHT)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    showValue(progress)
                    if (fromUser) onChange(progress)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        root.addView(seekBar)
        root.addView(divider(ctx))
        root.addView(buttonRow(ctx, listOf(
            "cancel" to {
                dialog.dismiss()
                onChange(start)
                onDone(start)
            },
            "set" to {
                dialog.dismiss()
                onChange(seekBar.progress)
                onDone(seekBar.progress)
            },
        )))
        show(dialog, root, 300)
    }

    fun intSlider(
        ctx: Context,
        title: String,
        min: Int,
        max: Int,
        current: Int,
        suffix: String,
        onChange: (Int) -> Unit = {},
        onDone: (Int) -> Unit,
    ) {
        val dialog = newDialog(ctx)
        val root = frame(ctx)
        root.addView(title(ctx, title)); root.addView(divider(ctx))

        val lo = min.coerceAtMost(max)
        val hi = max.coerceAtLeast(min)
        val start = current.coerceIn(lo, hi)
        val valueText = TextView(ctx).apply {
            font(ctx, 24f); gravity = Gravity.CENTER
            setPadding(dp(ctx, 20), dp(ctx, 20), dp(ctx, 20), dp(ctx, 8))
        }
        fun showValue(v: Int) {
            valueText.text = "$v$suffix"
            valueText.setTextColor(pal(ctx).foreground)
        }
        showValue(start)
        root.addView(valueText)

        val seekBar = SeekBar(ctx).apply {
            this.max = hi - lo; progress = start - lo
            setPadding(dp(ctx, 24), dp(ctx, 8), dp(ctx, 24), dp(ctx, 16))
            progressTintList = ColorStateList.valueOf(ThemeColor.CYAN)
            progressBackgroundTintList = ColorStateList.valueOf(ThemeColor.RED_DEEP)
            thumbTintList = ColorStateList.valueOf(ThemeColor.CYAN_BRIGHT)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    val v = lo + progress
                    showValue(v)
                    if (fromUser) onChange(v)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        root.addView(seekBar)
        root.addView(divider(ctx))
        root.addView(buttonRow(ctx, listOf(
            "cancel" to {
                dialog.dismiss()
                onChange(start)
                onDone(start)
            },
            "set" to {
                dialog.dismiss()
                val v = lo + seekBar.progress
                onChange(v)
                onDone(v)
            },
        )))
        show(dialog, root, 300)
    }

    // --- Scrollable app list dialog (recycled rows, same look as the home list) ---
    fun appList(ctx: Context, title: String, apps: List<AppInfo>, onTap: (AppInfo) -> Unit) {
        val dialog = newDialog(ctx)
        val root = frame(ctx)
        root.addView(title(ctx, "$title (${apps.size})"))
        root.addView(divider(ctx))

        val adapter = AppAdapter(onClick = { app, _ -> dialog.dismiss(); onTap(app) })
        adapter.setTypeface(tf(ctx), 0.93f * sizeMult(ctx))
        val list = RecyclerView(ctx).apply {
            layoutManager = LinearLayoutManager(ctx)
            this.adapter = adapter
            itemAnimator = null
            setHasFixedSize(true)
            setPadding(dp(ctx, 16), dp(ctx, 4), dp(ctx, 16), dp(ctx, 4))
            clipToPadding = false
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                (ctx.resources.displayMetrics.heightPixels * 0.55f).toInt().coerceAtMost(dp(ctx, 420)))
        }
        adapter.update(apps, "")
        // Long app lists get a filter box: type part of a name
        if (apps.size > 10) {
            val search = EditText(ctx).apply {
                hint = "search"; setHintTextColor(pal(ctx).muted)
                setTextColor(pal(ctx).foreground); font(ctx, 13f)
                background = GradientDrawable().apply { setColor(pal(ctx).searchBg); setStroke(dp(ctx, 1), pal(ctx).border) }
                setPadding(dp(ctx, 12), dp(ctx, 8), dp(ctx, 12), dp(ctx, 8))
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                imeOptions = EditorInfo.IME_ACTION_DONE or EditorInfo.IME_FLAG_NO_EXTRACT_UI
                isSingleLine = true
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    setMargins(dp(ctx, 16), dp(ctx, 10), dp(ctx, 16), dp(ctx, 4))
                }
                addTextChangedListener(object : android.text.TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                    override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                    override fun afterTextChanged(s: android.text.Editable?) {
                        val q = s?.toString()?.trim().orEmpty()
                        adapter.update(if (q.isEmpty()) apps else apps.filter { it.label.contains(q, ignoreCase = true) }, "")
                        list.scrollToPosition(0)
                    }
                })
            }
            root.addView(search)
            // Opening a picker shouldn't throw up the keyboard; it comes up when the box is tapped
            dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        root.addView(list)

        root.addView(divider(ctx))
        root.addView(buttonRow(ctx, listOf("close" to { dialog.dismiss() })))
        show(dialog, root, 300)
    }

    /**
     * Text input dialog.
     */
    fun textInput(ctx: Context, title: String, hint: String, prefill: String = "", onSubmit: (String) -> Unit) {
        val dialog = newDialog(ctx)
        val root = frame(ctx)
        root.addView(title(ctx, title)); root.addView(divider(ctx))

        val input = EditText(ctx).apply {
            setHint(hint); setHintTextColor(pal(ctx).muted)
            setText(prefill); setSelection(prefill.length)
            setTextColor(pal(ctx).foreground); font(ctx, 14f)
            background = GradientDrawable().apply { setColor(pal(ctx).searchBg); setStroke(dp(ctx, 1), pal(ctx).border) }
            setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            imeOptions = EditorInfo.IME_ACTION_DONE
            // Single-line input (Enter means done), but long text wraps instead of scrolling sideways.
            // Turning single line off would add the multi-line flag and make Enter insert a new line.
            isSingleLine = true; setHorizontallyScrolling(false); maxLines = 6
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                setMargins(dp(ctx, 16), dp(ctx, 14), dp(ctx, 16), dp(ctx, 14))
            }
        }
        val submit = { dialog.dismiss(); onSubmit(input.text.toString().trim()) }
        input.setOnEditorActionListener { _, id, _ -> if (id == EditorInfo.IME_ACTION_DONE) { submit(); true } else false }
        root.addView(input)
        root.addView(divider(ctx))
        root.addView(buttonRow(ctx, listOf("cancel" to { dialog.dismiss() }, "save" to submit)))

        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        show(dialog, root, 300)
        input.requestFocus()
    }


    /**
     * "Add task": a popup with the task text, an "important" checkbox and CANCEL / ADD, 120dp below
     * the centre of the space above the keyboard. [imeGuessPx] is the last keyboard inset seen (0 = unknown): the
     * popup opens straight at its final place and doesn't move while the keyboard slides in
     * ([showFixed]: fixed, 120dp below its former place). [onAdd] gets the trimmed text (never empty) and the important flag.
     */
    fun addTask(ctx: Context, imeGuessPx: Int, onAdd: (String, Boolean) -> Unit) {
        val dialog = newDialog(ctx)
        val root = frame(ctx)
        root.addView(title(ctx, "add task")); root.addView(divider(ctx))
        val input = EditText(ctx).apply {
            setHint("task"); setHintTextColor(pal(ctx).muted)
            setTextColor(pal(ctx).foreground); font(ctx, 14f)
            background = GradientDrawable().apply { setColor(pal(ctx).searchBg); setStroke(dp(ctx, 1), pal(ctx).border) }
            setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            imeOptions = EditorInfo.IME_ACTION_DONE
            isSingleLine = true; setHorizontallyScrolling(false); maxLines = 6
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                setMargins(dp(ctx, 16), dp(ctx, 14), dp(ctx, 16), dp(ctx, 4))
            }
        }
        var important = false
        val box = ImageView(ctx).apply {
            val s = dp(ctx, 32); layoutParams = LinearLayout.LayoutParams(s, s).apply { marginStart = -dp(ctx, 7) }
            setPadding(dp(ctx, 7), dp(ctx, 7), dp(ctx, 7), dp(ctx, 7))
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val label = TextView(ctx).apply {
            text = "important"; font(ctx, 13f)
            setPadding(dp(ctx, 6), 0, 0, 0)
        }
        val check = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(ctx, 16), dp(ctx, 6), dp(ctx, 16), dp(ctx, 10))
            isClickable = true; isFocusable = true
            addView(box); addView(label)
        }
        fun paint() {
            val c = if (important) pal(ctx).important else pal(ctx).muted
            box.setImageResource(if (important) R.drawable.ic_check_on else R.drawable.ic_check_off)
            box.imageTintList = android.content.res.ColorStateList.valueOf(c)
            label.setTextColor(if (important) pal(ctx).important else pal(ctx).text)
            check.contentDescription = "important, ${if (important) "checked" else "not checked"}"
        }
        paint()
        check.setOnClickListener { important = !important; paint() }
        val submit = {
            val text = input.text.toString().trim()
            if (text.isNotEmpty()) { dialog.dismiss(); onAdd(text, important) }
        }
        input.setOnEditorActionListener { _, id, event ->
            if (id == EditorInfo.IME_ACTION_DONE || event?.keyCode == android.view.KeyEvent.KEYCODE_ENTER) { submit(); true } else false
        }
        root.addView(input)
        root.addView(check)
        root.addView(divider(ctx))
        root.addView(buttonRow(ctx, listOf("cancel" to { dialog.dismiss() }, "add" to submit)))
        showFixed(dialog, root, 300, imeGuessPx)
        input.requestFocus()
    }

    /** Blur behind the add-task popup (API 31+, when the device allows cross-window blur). */
    private const val POPUP_BLUR_DP = 24
    /** Dim with the blur; without blur (API < 31 or blur off) a stronger dim keeps the text readable. */
    private const val POPUP_DIM_BLUR = 0.6f
    private const val POPUP_DIM_NO_BLUR = 0.9f

    /**
     * Shows [card] in a full-screen, transparent dialog window at a FIXED place: where it used to sit
     * (centred above the keyboard, using [imeAnchorPx], the keyboard height last seen on home, or 40%
     * of the screen before any) plus [PopupPlacement.ADD_TASK_DROP_DP]. Set once from the first layout; the
     * keyboard never moves or resizes it (ADJUST_NOTHING, IME insets ignored). Tapping outside the
     * card closes it. Background: a strong blur where available, else a strong dim.
     */
    private fun showFixed(dialog: Dialog, card: View, widthDp: Int, imeAnchorPx: Int) {
        val ctx = card.context
        val host = FrameLayout(ctx).apply { setOnClickListener { dialog.cancel() } }
        card.isClickable = true
        val maxW = (ctx.resources.displayMetrics.widthPixels * 0.9f).toInt()
        val lp = FrameLayout.LayoutParams(dp(ctx, widthDp).coerceAtMost(maxW), ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.CENTER_HORIZONTAL)
        host.addView(card, lp)
        dialog.setContentView(host)
        val w = dialog.window ?: return
        w.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        w.setWindowAnimations(android.R.style.Animation_Dialog)
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING)
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(w, false)
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        val blur = android.os.Build.VERSION.SDK_INT >= 31 &&
            (ctx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.isCrossWindowBlurEnabled == true
        if (blur && android.os.Build.VERSION.SDK_INT >= 31) {
            w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            w.attributes = w.attributes.apply { blurBehindRadius = dp(ctx, POPUP_BLUR_DP) }
        }
        w.setDimAmount(if (blur) POPUP_DIM_BLUR else POPUP_DIM_NO_BLUR)
        val anchor = imeAnchorPx.takeIf { it > 0 } ?: (ctx.resources.displayMetrics.heightPixels * 0.4f).toInt()
        // System bars only (the IME is ignored): kept as-is once known, so nothing moves later
        var barTop = -1
        var barBottom = 0
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(host) { _, insets ->
            if (barTop < 0) {
                val bars = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars() or androidx.core.view.WindowInsetsCompat.Type.displayCutout())
                barTop = bars.top; barBottom = bars.bottom
            }
            androidx.core.view.WindowInsetsCompat.CONSUMED
        }
        var placed = false
        host.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            if (placed || card.height == 0 || v.height == 0) return@addOnLayoutChangeListener
            placed = true
            val top = PopupPlacement.fixedCardTop(v.height, barTop.coerceAtLeast(0), barBottom, anchor, card.height, dp(ctx, PopupPlacement.ADD_TASK_DROP_DP))
            if (lp.topMargin != top) { lp.topMargin = top; card.post { card.layoutParams = lp } }
        }
        // Hidden until placed, so the first frame is already in its final place
        card.alpha = 0f
        card.viewTreeObserver.addOnPreDrawListener(object : android.view.ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (!placed || card.top != lp.topMargin) return true
                card.viewTreeObserver.removeOnPreDrawListener(this)
                card.alpha = 1f
                return true
            }
        })
        // Safety net: never leave the card invisible if a layout pass is skipped
        card.postDelayed({ card.alpha = 1f }, 250)
        dialog.show()
    }

    /**
     * A centred popup in the dialog style around [content] (e.g. the media console), with CLOSE.
     * [onDismiss] runs however it closes; returns the dialog so the caller can close it.
     */
    /**
     * A popup with [content] and a close button. [footerStart], when given, sits on the button row
     * at the start side, filling the room up to the close button (the media popup's volume slider).
     */
    fun popup(ctx: Context, title: String, content: View, footerStart: View? = null, onDismiss: () -> Unit): Dialog {
        val dialog = newDialog(ctx)
        val root = frame(ctx)
        root.addView(title(ctx, title)); root.addView(divider(ctx))
        root.addView(content)
        root.addView(divider(ctx))
        val buttons = buttonRow(ctx, listOf("close" to { dialog.dismiss() }))
        if (footerStart == null) root.addView(buttons)
        else {
            val row = FrameLayout(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                clipChildren = false
            }
            row.addView(buttons, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            val g = dp(ctx, Tokens.Space.GUTTER)
            val lp = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_VERTICAL or Gravity.START).apply {
                marginStart = g
                topMargin = dp(ctx, Tokens.Space.S4) / 2 - dp(ctx, Tokens.Space.S8) / 2
            }
            row.addView(footerStart, lp)
            // Keep the footer clear of the close button: end margin = the button's width plus a gap
            buttons.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                val b = (v as ViewGroup).getChildAt(0) ?: return@addOnLayoutChangeListener
                val rtl = v.layoutDirection == View.LAYOUT_DIRECTION_RTL
                val used = if (rtl) b.right else v.width - b.left
                val end = used + dp(ctx, Tokens.Layout.ACTION_GAP_DP)
                if (lp.marginEnd != end) { lp.marginEnd = end; footerStart.post { footerStart.layoutParams = lp } }
            }
            root.addView(row)
        }
        dialog.setOnDismissListener { onDismiss() }
        show(dialog, root, 340)
        return dialog
    }

    /**
     * The media popup's volume slider: STREAM_MUSIC through AudioManager (no permission needed), HUD
     * styled like the other sliders: a "vol" caption and a cyan-on-red.deep bar. Moves with the
     * hardware volume keys while shown.
     */
    fun mediaVolumeSlider(ctx: Context): View {
        val audio = ctx.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
        val stream = android.media.AudioManager.STREAM_MUSIC
        val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val label = TextView(ctx).apply {
            text = "vol"; font(ctx, Tokens.Type.CAPTION_SP); setTextColor(ThemeColor.TEXT_MUTED)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        row.addView(label, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        val bar = SeekBar(ctx).apply {
            max = runCatching { audio.getStreamMaxVolume(stream) }.getOrDefault(15).coerceAtLeast(1)
            progress = runCatching { audio.getStreamVolume(stream) }.getOrDefault(0)
            contentDescription = "media volume"
            setPadding(dp(ctx, Tokens.Space.S8), dp(ctx, Tokens.Space.S8), dp(ctx, Tokens.Space.S8), dp(ctx, Tokens.Space.S8))
            progressTintList = ColorStateList.valueOf(ThemeColor.CYAN)
            progressBackgroundTintList = ColorStateList.valueOf(ThemeColor.RED_DEEP)
            thumbTintList = ColorStateList.valueOf(ThemeColor.CYAN_BRIGHT)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, value: Int, fromUser: Boolean) {
                    // Fixed volume devices or DND can refuse: the bar just snaps back on the next read
                    if (fromUser) runCatching { audio.setStreamVolume(stream, value, 0) }
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {
                    runCatching { audio.getStreamVolume(stream) }.getOrNull()?.let { progress = it }
                }
            })
        }
        row.addView(bar, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        // Follow the volume keys (and other apps) while shown: system volume settings change
        val observer = object : android.database.ContentObserver(android.os.Handler(android.os.Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                runCatching { audio.getStreamVolume(stream) }.getOrNull()?.let { if (!bar.isPressed) bar.progress = it }
            }
        }
        row.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                runCatching { ctx.contentResolver.registerContentObserver(android.provider.Settings.System.CONTENT_URI, true, observer) }
            }
            override fun onViewDetachedFromWindow(v: View) {
                runCatching { ctx.contentResolver.unregisterContentObserver(observer) }
            }
        })
        return row
    }

    /**
     * Hex colour entry with a live swatch. Accepts #RRGGBB or #AARRGGBB (and #RGB).
     * [onSave] is only called with a normalised hex string.
     */
    fun colorInput(ctx: Context, title: String, currentHex: String, defaultHex: String, onSave: (String) -> Unit) {
        val dialog = newDialog(ctx)
        val root = frame(ctx)
        root.addView(title(ctx, title)); root.addView(divider(ctx))

        val stroke = dp(ctx, 1)
        val swatch = View(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 48), dp(ctx, 48)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                setMargins(0, dp(ctx, 16), 0, dp(ctx, 8))
            }
        }
        val status = TextView(ctx).apply {
            font(ctx, 11f); gravity = Gravity.CENTER
            setPadding(dp(ctx, 20), 0, dp(ctx, 20), dp(ctx, 8))
        }
        val input = EditText(ctx).apply {
            hint = "#rrggbb"; setHintTextColor(pal(ctx).muted)
            setText(currentHex); setSelection(text.length)
            setTextColor(pal(ctx).foreground); font(ctx, 14f)
            background = GradientDrawable().apply { setColor(pal(ctx).searchBg); setStroke(stroke, pal(ctx).border) }
            setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
            imeOptions = EditorInfo.IME_ACTION_DONE
            isSingleLine = true
            filters = arrayOf(android.text.InputFilter.LengthFilter(9))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                setMargins(dp(ctx, 16), dp(ctx, 8), dp(ctx, 16), dp(ctx, 8))
            }
        }
        var parsed: Int? = Palette.parseHex(currentHex)
        fun paint() {
            parsed = Palette.parseHex(input.text.toString())
            val ok = parsed != null
            swatch.background = GradientDrawable().apply {
                setColor(parsed ?: pal(ctx).searchBg)
                setStroke(stroke, if (ok) pal(ctx).dialogBorder else ThemeRole.ERROR)
            }
            // Errors are magenta and always read "!! "
            status.text = if (ok) Palette.formatHex(parsed!!) else "!! enter #rrggbb or #aarrggbb"
            status.setTextColor(if (ok) pal(ctx).muted else ThemeRole.ERROR)
        }
        paint()
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) = paint()
        })
        val save = {
            val color = Palette.parseHex(input.text.toString())
            if (color != null) { dialog.dismiss(); onSave(Palette.formatHex(color)) }
        }
        input.setOnEditorActionListener { _, id, _ -> if (id == EditorInfo.IME_ACTION_DONE) { save(); true } else false }
        root.addView(swatch)
        root.addView(status)
        root.addView(input)
        root.addView(divider(ctx))
        root.addView(buttonRow(ctx, listOf(
            "cancel" to { dialog.dismiss() },
            "reset" to {
                input.setText(defaultHex)
                input.setSelection(input.text.length)
            },
            "save" to save
        )))

        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        show(dialog, root, 300)
        input.requestFocus()
    }

    // --- Internals ---


    private fun newDialog(ctx: Context) = Dialog(ctx).apply {
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        setCancelable(true)
        setCanceledOnTouchOutside(true)
        // Close with the activity: home destroys settings (the launcher clears its task), and a dialog
        // still showing then leaks its window.
        val owner = ctx as? androidx.lifecycle.LifecycleOwner ?: return@apply
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_DESTROY && isShowing) dismiss()
        }
        owner.lifecycle.addObserver(observer)
        window?.decorView?.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {}
            override fun onViewDetachedFromWindow(v: View) { owner.lifecycle.removeObserver(observer) }
        })
    }

    private fun show(dialog: Dialog, root: View, widthDp: Int) {
        dialog.setContentView(root)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            val maxW = (context.resources.displayMetrics.widthPixels * 0.9f).toInt()
            setLayout(dp(context, widthDp).coerceAtMost(maxW), ViewGroup.LayoutParams.WRAP_CONTENT)
            setWindowAnimations(android.R.style.Animation_Dialog)
            setDimAmount(0.75f)
        }
        dialog.show()
    }

    private fun frame(ctx: Context) = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        // bg fill (translucent in glass mode), 1dp primary frame, the 6dp chamfer on the top-start
        // and bottom-end corners; 1dp padding keeps row presses inside the frame, and the bottom
        // keeps the end-aligned button clear of the bottom-end cut
        val f = ChamferedFrame.attach(this, chamferDp = Tokens.Shape.CHAMFER_DP, glowDp = 0f, border = pal(ctx).dialogBorder,
            fill = ActiveTheme.surface(ThemeColor.BG), contentPadDp = Tokens.Shape.BORDER_DP)
        setPadding(paddingLeft, paddingTop, paddingRight, (f.outerPx() + f.chamferPx / 2f).toInt())
    }

    private fun title(ctx: Context, t: String, subtitle: String? = null): View {
        val titleView = TextView(ctx).apply {
            // chromekit header: "// TITLE" in red caps
            text = "// " + t.uppercase(); setTextColor(pal(ctx).foreground); font(ctx, 14f)
            letterSpacing = Tokens.Type.HEADER_TRACKING_SP / Tokens.Type.HEADER_SP
            setPadding(dp(ctx, 20), dp(ctx, 16), dp(ctx, 20), dp(ctx, if (subtitle == null) 12 else 2))
        }
        if (subtitle == null) return titleView
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            addView(titleView)
            addView(TextView(ctx).apply {
                text = subtitle; setTextColor(pal(ctx).muted); font(ctx, 11f)
                setPadding(dp(ctx, 20), 0, dp(ctx, 20), dp(ctx, 12))
            })
        }
    }

    private fun titleWithToggle(ctx: Context, t: String, toggle: TitleToggle) = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        addView(title(ctx, t).apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
        val chip = TextView(ctx).apply {
            text = toggle.label; font(ctx, 12f); gravity = Gravity.CENTER
            setPadding(dp(ctx, 12), dp(ctx, 5), dp(ctx, 12), dp(ctx, 5))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { marginEnd = dp(ctx, 16) }
            isClickable = true; isFocusable = true
        }
        // Label is always bold (it previews what it does); on = selected (cyan on cyan.deep), off = red on red.dim
        fun paint() {
            val on = toggle.isOn()
            chip.typeface = Typeface.create(tf(ctx), Typeface.BOLD)
            hudChip(chip, on)
            chip.contentDescription = "${toggle.label} ${if (on) "on" else "off"}"
        }
        paint()
        chip.setOnClickListener {
            toggle.onToggle()
            // Re-font the whole dialog so its own text reflects the change immediately (bold off too)
            refont(ctx, chip.rootView)
            paint()
        }
        addView(chip)
    }

    /** Chips in the same style as the title toggle: the chosen one in the selected state. */
    private fun segmentedRow(ctx: Context, seg: Segmented) = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(ctx, 20), dp(ctx, 12), dp(ctx, 12), dp(ctx, 12))
        addView(TextView(ctx).apply {
            text = seg.label; setTextColor(pal(ctx).muted); font(ctx, 12f)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        val chips = seg.options.map { option ->
            TextView(ctx).apply {
                text = option; font(ctx, 12f); gravity = Gravity.CENTER
                setPadding(dp(ctx, 10), dp(ctx, 5), dp(ctx, 10), dp(ctx, 5))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    .apply { marginEnd = dp(ctx, 8) }
                isClickable = true; isFocusable = true
            }
        }
        fun paint() {
            val selected = seg.selected()
            chips.forEachIndexed { i, chip ->
                val on = i == selected
                chip.typeface = tf(ctx)
                hudChip(chip, on)
                chip.contentDescription = "${seg.label} ${seg.options[i]}${if (on) ", selected" else ""}"
            }
        }
        chips.forEachIndexed { i, chip ->
            chip.setOnClickListener { seg.onSelect(i); refont(ctx, chip.rootView); paint() }
            addView(chip)
        }
        paint()
    }

    /**
     * List or grid, with a columns slider that appears once grid is picked. Picking list closes the
     * dialog; with grid it stays open so the size can be set. Every change is passed on straight away.
     */
    /** List, names-only list or grid; picking grid reveals a columns slider. */
    fun gridPicker(ctx: Context, title: String, isGrid: Boolean, icons: Boolean, columns: Int, min: Int, max: Int,
                   onChange: (grid: Boolean, icons: Boolean, columns: Int) -> Unit) {
        val dialog = newDialog(ctx)
        val root = frame(ctx)
        root.addView(title(ctx, title)); root.addView(divider(ctx))
        var grid = isGrid
        var withIcons = icons || isGrid
        var cols = columns.coerceIn(min, max)

        val sizeLabel = TextView(ctx).apply {
            setTextColor(pal(ctx).muted); font(ctx, 12f)
            setPadding(dp(ctx, 20), dp(ctx, 14), dp(ctx, 20), dp(ctx, 4))
        }
        fun showSize() { sizeLabel.text = "columns · $cols" }
        val sizeSection = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            addView(sizeLabel)
            addView(SeekBar(ctx).apply {
                this.max = max - min; progress = cols - min
                setPadding(dp(ctx, 24), dp(ctx, 8), dp(ctx, 24), dp(ctx, 16))
                progressTintList = ColorStateList.valueOf(ThemeColor.CYAN)
                progressBackgroundTintList = ColorStateList.valueOf(ThemeColor.RED_DEEP)
                thumbTintList = ColorStateList.valueOf(ThemeColor.CYAN_BRIGHT)
                contentDescription = "columns"
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(sb: SeekBar?, value: Int, fromUser: Boolean) {
                        cols = value + min; showSize(); onChange(true, true, cols)
                    }
                    override fun onStartTrackingTouch(sb: SeekBar?) {}
                    override fun onStopTrackingTouch(sb: SeekBar?) {}
                })
            })
        }

        lateinit var listRow: LinearLayout
        lateinit var namesRow: LinearLayout
        lateinit var gridRow: LinearLayout
        fun paint() {
            for ((r, on) in listOf(listRow to (!grid && withIcons), namesRow to (!grid && !withIcons), gridRow to grid)) {
                (r.getChildAt(0) as android.widget.ImageView).apply {
                    setImageResource(if (on) R.drawable.ic_radio_on else R.drawable.ic_radio_off)
                    imageTintList = ColorStateList.valueOf(if (on) ThemeRole.SELECTED else pal(ctx).muted)
                }
                HudPress.setRestingTextColor(r.getChildAt(1) as TextView, if (on) ThemeRole.SELECTED else pal(ctx).option)
                (r.background as? HudPressDrawable)?.selected = on
            }
            sizeSection.visibility = if (grid) View.VISIBLE else View.GONE
            showSize()
        }
        listRow = row(ctx, R.drawable.ic_radio_off, pal(ctx).muted, "list", pal(ctx).option) {
            grid = false; withIcons = true; onChange(false, true, cols); dialog.dismiss()
        }
        namesRow = row(ctx, R.drawable.ic_radio_off, pal(ctx).muted, "list - without icons", pal(ctx).option) {
            grid = false; withIcons = false; onChange(false, false, cols); dialog.dismiss()
        }
        gridRow = row(ctx, R.drawable.ic_radio_off, pal(ctx).muted, "grid", pal(ctx).option) {
            grid = true; withIcons = true; onChange(true, true, cols); paint()
        }
        root.addView(list(ctx, listOf(listRow, namesRow, gridRow)))
        root.addView(sizeSection)
        root.addView(divider(ctx))
        root.addView(buttonRow(ctx, listOf("done" to { dialog.dismiss() })))
        paint()
        show(dialog, root, 290)
    }

    private fun divider(ctx: Context) = View(ctx).apply {
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 1))
        setBackgroundColor(ThemeRole.DIVIDER)
    }

    /** Labels whose confirm is destructive, so the button reads [ ! LABEL ]. */
    private val DESTRUCTIVE = setOf("remove", "reset", "uninstall", "delete")

    /**
     * One row of [HudButton]s, end-aligned at the bottom of the dialog. A label ending in ↗ opens a
     * website: the arrow is drawn as an icon, since fonts draw it tiny.
     */
    private fun buttonRow(ctx: Context, buttons: List<Pair<String, () -> Unit>>, destructive: Set<String> = emptySet()) = HudActionRow(ctx).apply {
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        val g = dp(ctx, Tokens.Space.GUTTER)
        setPadding(g, dp(ctx, Tokens.Space.S4), g, dp(ctx, Tokens.Space.S8))
        clipChildren = false
        buttons.forEach { (label, action) ->
            val external = label.endsWith("↗")
            val plain = label.removeSuffix("↗").trimEnd()
            addButton(HudButton(ctx).apply {
                setLabel(plain, destructive = label in destructive)
                if (external) {
                    setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.ic_external, 0)
                    compoundDrawablePadding = dp(ctx, 6)
                    contentDescription = "$plain, opens a website"
                }
                setOnClickListener { HeaderDividerHost.pulseHeaderFrom(ctx); action() }
            })
        }
    }

    /** Full-row press: red fill, black label, 140ms latch, phosphor step-off, KEYBOARD_TAP haptic. */
    private fun pressable(v: View, onClick: () -> Unit) {
        v.isFocusable = true
        HudPress.row(v)
        v.setOnClickListener { onClick() }
    }

    /** A small framed chip with the full state model: normal red on red.dim, selected cyan on cyan.deep. */
    private fun hudChip(chip: TextView, on: Boolean) {
        val d = (chip.background as? HudPressDrawable)
            ?: HudPressDrawable(chip.resources.displayMetrics, HudPressDrawable.Style.BUTTON).also { chip.background = it }
        d.selected = on
        fun label() = chip.setTextColor(when (d.visual) {
            HudPressDrawable.Visual.PRESSED -> ThemeRole.ON_FILL
            HudPressDrawable.Visual.DECAY -> ThemeColor.RED
            else -> if (on) ThemeRole.SELECTED else ThemeRole.COMMAND
        })
        d.onVisual = { label() }
        label()
    }

    /** Old dialog sizes (mono, 9-14sp) mapped onto the chromekit type scale for Rajdhani. */
    private fun tokenSp(sp: Float): Float = when {
        sp >= 14f -> Tokens.Type.HEADER_SP
        sp >= 13f -> Tokens.Type.BODY_SP
        sp >= 12f -> Tokens.Type.LABEL_SP
        else -> Tokens.Type.CAPTION_SP
    }
}
