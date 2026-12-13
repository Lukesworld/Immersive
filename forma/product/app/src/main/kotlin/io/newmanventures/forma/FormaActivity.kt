package io.newmanventures.forma

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.TextWatcher
import android.text.Editable
import android.view.View
import android.view.WindowInsets
import android.widget.*
import java.util.concurrent.Executors

/** Internal shell, not compatible with the original app's installed data or signing key. */
class FormaActivity : Activity() {
    private val worker = Executors.newSingleThreadExecutor()
    private var apps = emptyList<AppEntry>()
    private lateinit var repository: InstalledApps
    private lateinit var root: LinearLayout
    private var drawer = false

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        repository = InstalledApps(applicationContext)
        renderHome()
        worker.execute {
            val loaded = runCatching(repository::load)
            runOnUiThread {
                if (!isDestroyed) {
                    apps = loaded.getOrDefault(emptyList())
                    if (drawer) renderDrawer()
                }
            }
        }
    }

    override fun onDestroy() = try { worker.shutdownNow(); Unit } finally { super.onDestroy() }

    private fun showSettings(action: String) {
        try { startActivity(Intent(action)) }
        catch (_: ActivityNotFoundException) { unavailable() }
        catch (_: SecurityException) { unavailable() }
    }

    private fun unavailable() =
        Toast.makeText(this, "Not available on this device.", Toast.LENGTH_SHORT).show()

    private fun frame() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setOnApplyWindowInsetsListener { v, insets ->
                val pad = (20 * resources.displayMetrics.density).toInt()
                if (Build.VERSION.SDK_INT >= 30) {
                    val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                    val ime = insets.getInsets(WindowInsets.Type.ime())
                    v.setPadding(pad + bars.left, pad + bars.top, pad + bars.right, pad + maxOf(bars.bottom, ime.bottom))
                } else v.setPadding(pad, pad, pad, pad)
                insets
            }
        }
        setContentView(root)
        root.requestApplyInsets()
    }

    private fun button(title: String, action: () -> Unit) =
        root.addView(Button(this).apply { text = title; isAllCaps = false; setOnClickListener { action() } })

    private fun renderHome() {
        drawer = false
        frame()
        root.addView(TextView(this).apply {
            text = "Forma"; textSize = 38f; if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
        })
        button("Find apps") { renderDrawer() }
        button("Control centre") {
            AlertDialog.Builder(this).setTitle("Control centre")
                .setMessage(WindowControls.description(this))
                .setPositiveButton("Default Home") { _, _ -> showSettings(Settings.ACTION_HOME_SETTINGS) }
                .setNeutralButton("Display") { _, _ -> showSettings(Settings.ACTION_DISPLAY_SETTINGS) }
                .setNegativeButton("Close", null).show()
        }
    }

    private fun renderDrawer() {
        drawer = true
        frame()
        button("Home") { renderHome() }
        val input = EditText(this).apply { hint = "Search installed apps"; isSingleLine = true }
        root.addView(input)
        val list = ListView(this)
        root.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        val rows = ArrayAdapter<String>(this, android.R.layout.simple_list_item_1)
        list.adapter = rows
        var matches = emptyList<AppEntry>()
        fun filter(query: String) {
            matches = repository.search(apps, query)
            rows.clear(); rows.addAll(matches.map { it.title })
        }
        filter("")
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun afterTextChanged(s: Editable?) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = filter(s.toString())
        })
        list.setOnItemClickListener { _, _, position, _ ->
            matches.getOrNull(position)?.let { item ->
                try { startActivity(Intent.makeMainActivity(item.component)) }
                catch (_: ActivityNotFoundException) { unavailable() }
                catch (_: SecurityException) { unavailable() }
            }
        }
    }

    @Deprecated("Use platform predictive back once the production navigation graph is in place.")
    override fun onBackPressed() {
        if (drawer) renderHome() else super.onBackPressed()
    }
}
