package io.newmanventures.forma

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.text.TextUtils
import android.view.Gravity
import android.view.WindowInsets
import android.view.inputmethod.InputMethodManager
import android.widget.*
import java.util.concurrent.Executors

/** Internal shell; the immutable original remains separately installed and signed. */
class FormaActivity : Activity() {
    private val worker = Executors.newSingleThreadExecutor()
    private var apps = emptyList<AppEntry>()
    private var indexReady = false
    private var indexingFailed = false
    private lateinit var repository: InstalledApps
    private lateinit var layouts: LayoutStore
    private lateinit var root: LinearLayout
    private var drawer = false
    private var query = ""
    private var refreshDrawer: (() -> Unit)? = null
    private var refreshDock: (() -> Unit)? = null

    private data class Palette(val background: Int, val panel: Int, val main: Int, val muted: Int, val action: Int, val onAction: Int)
    private val colors get() = if (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES) {
        Palette(0xff181d1b.toInt(), 0xff292f2b.toInt(), 0xfff4f6ed.toInt(), 0xffbec8be.toInt(), 0xffc9f3a7.toInt(), 0xff1e2a1d.toInt())
    } else {
        Palette(0xfff5f6ee.toInt(), 0xffe8eee2.toInt(), 0xff252f28.toInt(), 0xff505d54.toInt(), 0xff315744.toInt(), Color.WHITE)
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        repository = InstalledApps(applicationContext)
        layouts = LayoutStore(AndroidLayoutStorage(getSharedPreferences("forma.layout.v1", MODE_PRIVATE)))
        applyControls()
        query = state?.getString("query").orEmpty()
        if (state?.getBoolean("drawer") == true) renderDrawer(false) else renderHome()
        worker.execute {
            val loaded = runCatching(repository::load)
            runOnUiThread {
                if (!isDestroyed) {
                    apps = loaded.getOrDefault(emptyList())
                    indexReady = true
                    indexingFailed = loaded.isFailure
                    refreshDrawer?.invoke()
                    refreshDock?.invoke()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (drawer && intent.hasCategory(Intent.CATEGORY_HOME)) closeDrawer()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("drawer", drawer)
        outState.putString("query", query)
    }

    override fun onDestroy() = try { worker.shutdownNow(); Unit } finally { super.onDestroy() }

    private fun applyControls() {
        val controls = layouts.controls(layouts.active())
        WindowControls.apply(window, controls.dim, controls.awake)
    }

    private fun showSettings(action: String) = safeStart(Intent(action))

    private fun safeStart(intent: Intent) {
        try { startActivity(intent) }
        catch (_: ActivityNotFoundException) { toast("Not available on this device.") }
        catch (_: SecurityException) { toast("Android didn’t allow this action.") }
    }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    private fun dp(value: Int) = (value * resources.displayMetrics.density + 0.5f).toInt()
    private fun surface(color: Int, corner: Int = 18) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(corner).toFloat()
    }

    private fun frame(scroll: Boolean) {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(colors.background)
            isFocusableInTouchMode = true
        }
        val container = if (scroll) ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(colors.background)
            addView(root)
        } else root
        container.setOnApplyWindowInsetsListener { _, insets ->
            val pad = dp(20)
            if (Build.VERSION.SDK_INT >= 30) {
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                val ime = insets.getInsets(WindowInsets.Type.ime())
                root.setPadding(pad + bars.left, pad + bars.top, pad + bars.right, pad + maxOf(bars.bottom, ime.bottom))
            } else root.setPadding(pad, pad, pad, pad)
            insets
        }
        setContentView(container)
        root.requestFocus()
        container.requestApplyInsets()
    }

    private fun label(s: String, size: Float, color: Int) = TextView(this).apply {
        text = s; textSize = size; setTextColor(color)
    }

    private fun action(title: String, primary: Boolean = false, perform: () -> Unit) = Button(this).apply {
        text = title; isAllCaps = false; minimumHeight = dp(52)
        setTextColor(if (primary) colors.onAction else colors.main)
        background = surface(if (primary) colors.action else colors.panel)
        setPadding(dp(14), dp(6), dp(14), dp(6))
        setOnClickListener { perform() }
    }

    private fun row(view: android.view.View, gap: Int = 10) = root.addView(
        view, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(gap) }
    )

    private fun chooseLayout() {
        val all = Layout.entries
        AlertDialog.Builder(this).setTitle("Home layout")
            .setSingleChoiceItems(all.map { it.title }.toTypedArray(), all.indexOf(layouts.active())) { dialog, selected ->
                layouts.choose(all[selected]); applyControls(); dialog.dismiss(); renderHome()
            }.setNegativeButton("Cancel", null).show()
    }

    private fun editControls() {
        val mode = layouts.active()
        val start = layouts.controls(mode)
        val selected = booleanArrayOf(start.dim, start.awake)
        val editor = AlertDialog.Builder(this).setTitle(mode.title + " · window controls")
            .setMultiChoiceItems(arrayOf("Dim Forma to 30%", "Keep screen awake in Forma"), selected) { _, i, checked ->
                selected[i] = checked
            }.setNegativeButton("Cancel", null)
            .setPositiveButton("Apply to layout") { _, _ ->
                layouts.apply(mode, HomeControls(selected[0], selected[1])); applyControls(); renderHome()
            }
        if (layouts.previous(mode) != null) editor.setNeutralButton("Undo change") { _, _ ->
            layouts.undo(mode); applyControls(); renderHome()
        }
        editor.show()
    }

    private fun controlCentre() {
        AlertDialog.Builder(this).setTitle("Control centre")
            .setItems(arrayOf("Edit layout controls", "What Forma can control", "Android display settings", "Change default Home")) { _, i ->
                when (i) {
                    0 -> editControls()
                    1 -> AlertDialog.Builder(this).setTitle("Capability status")
                        .setMessage(WindowControls.description(this)).setPositiveButton("Done", null).show()
                    2 -> showSettings(Settings.ACTION_DISPLAY_SETTINGS)
                    else -> showSettings(Settings.ACTION_HOME_SETTINGS)
                }
            }.setNegativeButton("Close", null).show()
    }

    private fun renderHome() {
        drawer = false
        refreshDrawer = null
        frame(scroll = true)
        val active = layouts.active()
        val profile = layouts.profile(active)
        root.addView(label(active.title.uppercase(), 13f, colors.muted))
        row(label("Forma", 42f, colors.main).apply {
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
        }, 8)
        row(label(
            (if (profile.dimHome) "Dim home" else "System brightness") + "  ·  " +
                (if (profile.stayAwake) "Screen stays awake in Forma" else "System timeout"),
            14f, colors.muted
        ), 6)
        root.addView(android.view.View(this).apply { minimumHeight = dp(24) }, LinearLayout.LayoutParams(1, 0, 1f))
        val dock = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        row(dock)
        refreshDock = {
            dock.removeAllViews()
            val byKey = apps.associateBy { it.key }
            val visible = profile.pins.mapNotNull(byKey::get)
            if (visible.isEmpty()) dock.addView(label(
                when {
                    !indexReady -> "Finding your apps…"
                    indexingFailed -> "App list unavailable."
                    profile.pins.isNotEmpty() -> "Pinned apps are unavailable. Long-press an available app to change pins."
                    else -> "Hold a search result to pin it."
                }, 14f, colors.muted
            ))
            visible.forEach { app ->
                val item = action(app.title) { launch(app) }.apply {
                    maxLines = 2; ellipsize = TextUtils.TruncateAt.END
                    contentDescription = "Pinned: " + app.title
                    setOnLongClickListener { appMenu(app); true }
                }
                dock.addView(item, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(4) })
            }
        }
        refreshDock?.invoke()
        row(action("Find apps", true) { renderDrawer(true) }, 12)
        row(action("Layout: " + active.title) { chooseLayout() }, 8)
        row(action("Control centre") { controlCentre() }, 8)
    }

    private fun launch(app: AppEntry) = safeStart(Intent.makeMainActivity(app.component))

    private fun appMenu(app: AppEntry) {
        val active = layouts.active()
        val pinned = app.key in layouts.profile(active).pins
        AlertDialog.Builder(this).setTitle(app.title)
            .setItems(arrayOf(if (pinned) "Remove from dock" else "Pin to this dock", "App info")) { _, selected ->
                if (selected == 0) {
                    if (!layouts.togglePin(active, app.key)) toast("Dock is full. Remove a pin first.")
                    else if (drawer) toast(if (pinned) "Removed from dock" else "Pinned to " + active.title)
                    else renderHome()
                } else safeStart(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", app.component.packageName, null)))
            }.setNegativeButton("Cancel", null).show()
    }

    private fun renderDrawer(keyboard: Boolean) {
        drawer = true
        refreshDock = null
        frame(scroll = false)
        row(action("Back to Home") { closeDrawer() }, 0)
        val input = EditText(this).apply {
            hint = "Search installed apps"; isSingleLine = true; setText(query)
            setTextColor(colors.main); setHintTextColor(colors.muted)
        }
        row(input, 8)
        val list = ListView(this)
        val notice = label("", 14f, colors.muted)
        row(notice, 3)
        root.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        val rows = object : ArrayAdapter<String>(this, android.R.layout.simple_list_item_1) {
            override fun getView(position: Int, convertView: android.view.View?, parent: android.view.ViewGroup): android.view.View =
                super.getView(position, convertView, parent).also { (it as TextView).setTextColor(colors.main) }
        }
        list.adapter = rows
        var matches = emptyList<AppEntry>()
        refreshDrawer = {
            matches = repository.search(apps, query)
            rows.setNotifyOnChange(false); rows.clear(); rows.addAll(matches.map { it.title }); rows.notifyDataSetChanged()
            notice.text = when {
                indexingFailed -> "App list unavailable."
                !indexReady -> "Finding apps…"
                matches.isEmpty() -> "No matching apps."
                else -> ""
            }
        }
        refreshDrawer?.invoke()
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun afterTextChanged(s: Editable?) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                query = s.toString(); refreshDrawer?.invoke()
            }
        })
        list.setOnItemClickListener { _, _, position, _ -> matches.getOrNull(position)?.let(::launch) }
        list.setOnItemLongClickListener { _, _, position, _ ->
            matches.getOrNull(position)?.let { appMenu(it); true } ?: false
        }
        if (keyboard) {
            input.requestFocus()
            input.post {
                if (drawer && input.isAttachedToWindow) {
                    getSystemService(InputMethodManager::class.java)?.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
                }
            }
        }
    }

    private fun closeDrawer() {
        currentFocus?.windowToken?.let { getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(it, 0) }
        query = ""
        renderHome()
    }

    @Deprecated("Legacy fallback for Android versions and configuration without predictive back.")
    override fun onBackPressed() {
        if (drawer) closeDrawer() else super.onBackPressed()
    }
}
