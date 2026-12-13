package io.newmanventures.forma.prototype;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.*;
import android.text.format.DateFormat;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;

public final class HomeActivity extends Activity {
    static final int MATCH = -1, WRAP = -2;
    static final int BG = 0xff191c22, SURFACE = 0xff272c35, FG = 0xfff2f4ed,
                     MUTED = 0xffc4c9c1, ACCENT = 0xffd6faaa;
    static final int MAX_PINS = 4;
    private final ExecutorService loader = Executors.newSingleThreadExecutor();
    private final ArrayList<Entry> apps = new ArrayList<>();
    private final LinkedHashSet<String> pins = new LinkedHashSet<>();
    private final BrowserAdapter adapter = new BrowserAdapter();
    private static final String[] MODES = {"Everyday", "Focus"};
    private int mode;
    private static final int DIM = 1, AWAKE = 2;
    private String modeKey(String name) { return name + "." + mode; }
    private int controls() { return getPreferences(MODE_PRIVATE).getInt(modeKey("profile.controls"), 0) & 3; }

    private void applyWindowControls() {
        int rules = controls();
        android.view.WindowManager.LayoutParams params = getWindow().getAttributes();
        params.screenBrightness = (rules & DIM) != 0 ? 0.30f : -1.0f;
        getWindow().setAttributes(params);
        if ((rules & AWAKE) != 0) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private String capabilityStatus() {
        android.os.PowerManager power = getSystemService(android.os.PowerManager.class);
        boolean saver = power != null && power.isPowerSaveMode();
        boolean home;
        if (Build.VERSION.SDK_INT >= 29) {
            android.app.role.RoleManager roles = getSystemService(android.app.role.RoleManager.class);
            home = roles != null && roles.isRoleAvailable(android.app.role.RoleManager.ROLE_HOME)
                    && roles.isRoleHeld(android.app.role.RoleManager.ROLE_HOME);
        } else {
            ResolveInfo info = pm.resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0);
            home = info != null && info.activityInfo != null && getPackageName().equals(info.activityInfo.packageName);
        }
        return "Default Home: " + (home ? "Forma" : "another app or not selected") +
                "\nBattery Saver: " + (saver ? "on" : "off") +
                "\nSystem controls: Android settings shortcuts only. No admin access requested.";
    }

    private void editControls() {
        final int before = controls();
        final boolean[] choices = {(before & DIM) != 0, (before & AWAKE) != 0};
        AlertDialog.Builder dialog = new AlertDialog.Builder(this)
            .setTitle(MODES[mode] + " · Home-only controls")
            .setMultiChoiceItems(new String[]{"Dim Forma to 30%", "Keep display awake in Forma"}, choices,
                (d, index, checked) -> choices[index] = checked)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Apply to this layout", (d, i) -> {
                int after = (choices[0] ? DIM : 0) | (choices[1] ? AWAKE : 0);
                if (after == before) return;
                getPreferences(MODE_PRIVATE).edit().putInt(modeKey("profile.previous"), before)
                    .putInt(modeKey("profile.controls"), after).apply();
                applyWindowControls(); showHome();
            });
        if (getPreferences(MODE_PRIVATE).contains(modeKey("profile.previous"))) {
            dialog.setNeutralButton("Undo last change", (d, i) -> {
                int previous = getPreferences(MODE_PRIVATE).getInt(modeKey("profile.previous"), 0) & 3;
                getPreferences(MODE_PRIVATE).edit().remove(modeKey("profile.previous"))
                    .putInt(modeKey("profile.controls"), previous).apply();
                applyWindowControls(); showHome();
            });
        }
        dialog.show();
    }
    private PackageManager pm;
    private LinearLayout root, dock;
    private EditText search;
    private boolean drawer, loading = true, error, refreshQueued;
    private int generation;
    private final BroadcastReceiver packages = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { refresh(); }
    };

    private static final class Entry {
        final String label, key, normalized, id;
        final ComponentName component;
        Entry(String label, ComponentName component) {
            this.label = label;
            this.component = component;
            key = component.flattenToString();
            normalized = SearchOrder.normalize(label);
            id = SearchOrder.normalize(component.getPackageName());
        }
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        pm = getPackageManager();
        mode = Math.min(1, Math.max(0, getPreferences(MODE_PRIVATE).getInt("mode", 0)));
        loadPins();
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED); f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED); f.addDataScheme("package");
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(packages, f, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(packages, f);
        if (state != null && state.getBoolean("drawer")) showDrawer(state.getString("query", ""), false);
        else showHome();
        applyWindowControls();
        refresh();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean("drawer", drawer);
        if (drawer && search != null) state.putString("query", search.getText().toString());
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (drawer) { hideKeyboard(); showHome(); }
    }

    @Override protected void onDestroy() {
        unregisterReceiver(packages);
        loader.shutdownNow();
        super.onDestroy();
    }

    @Override public void onBackPressed() {
        if (drawer) { hideKeyboard(); showHome(); }
        else super.onBackPressed();
    }

    private void refresh() {
        ++generation;
        if (refreshQueued) return;
        refreshQueued = true;
        final int ticket = generation;
        loader.execute(() -> {
            ArrayList<Entry> listing = new ArrayList<>();
            boolean ok;
            try {
                final Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
                Set<String> keys = new HashSet<>();
                for (ResolveInfo info : pm.queryIntentActivities(i, 0)) {
                    if (info.activityInfo == null || getPackageName().equals(info.activityInfo.packageName)) continue;
                    ComponentName c = new ComponentName(info.activityInfo.packageName, info.activityInfo.name);
                    if (keys.add(c.flattenToString())) listing.add(new Entry(info.loadLabel(pm).toString(), c));
                }
                listing.sort(Comparator.comparing((Entry e) -> e.normalized).thenComparing(e -> e.key));
                ok = true;
            } catch (RuntimeException ex) { ok = false; }
            final boolean success = ok;
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                refreshQueued = false;
                if (ticket != generation) { refresh(); return; }
                loading = false;
                error = !success;
                if (success) { apps.clear(); apps.addAll(listing); }
                if (drawer && search != null) filter(search.getText().toString());
                else drawPins();
            });
        });
    }

    private String pinKey() { return "pins.v1." + mode; }
    private void loadPins() {
        pins.clear();
        for (String key : getPreferences(MODE_PRIVATE).getString(pinKey(), "").split("\n"))
            if (!key.isEmpty() && pins.size() < MAX_PINS) pins.add(key);
    }

    private void switchMode() {
        new AlertDialog.Builder(this).setTitle("Home layout")
            .setSingleChoiceItems(MODES, mode, (dialog, index) -> {
                dialog.dismiss(); mode = index;
                getPreferences(MODE_PRIVATE).edit().putInt("mode", mode).apply();
                loadPins(); applyWindowControls(); showHome();
            }).setNegativeButton("Cancel", null).show();
    }

    private void controlCentre() {
        new AlertDialog.Builder(this).setTitle("Control centre")
            .setItems(new String[]{"Configure this layout", "What Forma can control", "Display & brightness", "Sound & vibration", "Wi-Fi", "Accessibility settings", "Change default Home"}, (d,i) -> {
                if (i == 0) { editControls(); return; }
                if (i == 1) {
                    new AlertDialog.Builder(this).setTitle("Capability status").setMessage(capabilityStatus())
                        .setPositiveButton("Done", null).show(); return;
                }
                i -= 2;
                if (i == 0) safeStart(new Intent(Settings.ACTION_DISPLAY_SETTINGS));
                else if (i == 1) safeStart(new Intent(Settings.ACTION_SOUND_SETTINGS));
                else if (i == 2) safeStart(new Intent(Settings.ACTION_WIFI_SETTINGS));
                else if (i == 3) safeStart(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                else homeSettings();
            }).setNegativeButton("Close", null).show();
    }

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    private GradientDrawable card(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }

    private TextView label(String s, int size, int color) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        return t;
    }

    private TextView action(String s, boolean primary, Runnable run) {
        TextView t = label(s, 16, primary ? BG : FG);
        t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setMinHeight(dp(48)); t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(dp(14), dp(8), dp(14), dp(8));
        t.setBackground(card(primary ? ACCENT : SURFACE, 16)); t.setFocusable(true);
        t.setOnClickListener(v -> run.run());
        t.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View v, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(v, info);
                info.setClassName(Button.class.getName());
            }
        });
        return t;
    }

    private void margin(View v, int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
        lp.topMargin = dp(top); root.addView(v, lp);
    }

    private void frame() {
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG); root.setFocusableInTouchMode(true);
        root.setPadding(dp(20), dp(18), dp(20), dp(16));
        root.setOnApplyWindowInsetsListener((v, in) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets s = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                int ime = in.getInsets(WindowInsets.Type.ime()).bottom;
                v.setPadding(dp(20)+s.left, dp(18)+s.top, dp(20)+s.right, dp(16)+Math.max(s.bottom, ime));
            } else {
                v.setPadding(dp(20)+in.getSystemWindowInsetLeft(), dp(18)+in.getSystemWindowInsetTop(),
                        dp(20)+in.getSystemWindowInsetRight(), dp(16)+in.getSystemWindowInsetBottom());
            }
            return in;
        });
        if (drawer) {
            setContentView(root);
        } else {
            ScrollView page = new ScrollView(this);
            page.setFillViewport(true); page.setBackgroundColor(BG);
            page.addView(root, new ScrollView.LayoutParams(MATCH, WRAP));
            setContentView(page);
        }
        root.requestFocus(); root.requestApplyInsets();
    }

    private void showHome() {
        drawer = false; search = null;
        frame();
        TextView brand = label("F O R M A", 13, ACCENT);
        brand.setContentDescription("Forma"); root.addView(brand);
        TextView heading = label("Home", 40, FG);
        heading.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        heading.setAccessibilityHeading(true); margin(heading, 12);
        TextView date = label(DateFormat.getMediumDateFormat(this).format(new Date()), 16, MUTED);
        margin(date, 2);
        String profile = ((controls() & DIM) != 0 ? "Dim home" : "System brightness") + "  ·  " +
                        ((controls() & AWAKE) != 0 ? "Stay awake on Home" : "System screen timeout");
        margin(label(profile, 14, MUTED), 12);
        View spacer = new View(this);
        spacer.setMinimumHeight(dp(22));
        root.addView(spacer, new LinearLayout.LayoutParams(1, 0, 1));
        dock = new LinearLayout(this); dock.setOrientation(LinearLayout.HORIZONTAL); margin(dock, 10);
        drawPins();
        margin(action("Find apps", true, () -> showDrawer("", true)), 12);
        margin(action("Layout: " + MODES[mode], false, this::switchMode), 8);
        margin(action("Control centre", false, this::controlCentre), 8);
    }

    private void drawPins() {
        if (drawer || dock == null) return;
        dock.removeAllViews();
        for (String pin : pins) {
            Entry e = null;
            for (Entry x : apps) if (x.key.equals(pin)) { e = x; break; }
            if (e == null) continue;
            final Entry item = e;
            TextView cell = action(e.label, false, () -> open(item));
            cell.setMaxLines(2); cell.setEllipsize(TextUtils.TruncateAt.END); cell.setTextSize(13);
            cell.setContentDescription("Pinned: " + e.label);
            cell.setGravity(Gravity.CENTER); cell.setPadding(dp(3), dp(5), dp(3), dp(5));
            cell.setOnLongClickListener(v -> { itemMenu(item); return true; });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, WRAP, 1);
            lp.setMarginEnd(dp(4)); dock.addView(cell, lp);
        }
        if (dock.getChildCount() == 0) dock.addView(label("Hold an app to pin it here.", 14, MUTED));
    }

    private void showDrawer(String query, boolean keyboard) {
        drawer = true; dock = null; frame();
        margin(action("Home", false, () -> { hideKeyboard(); showHome(); }), 0);
        search = new EditText(this);
        search.setSingleLine(true); search.setTextColor(FG); search.setHintTextColor(MUTED);
        search.setHint("Search installed apps"); search.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setPadding(dp(14), dp(9), dp(14), dp(9));
        search.setBackground(card(SURFACE, 16)); search.setMinHeight(dp(52));
        margin(search, 10);
        ListView result = new ListView(this);
        result.setAdapter(adapter);
        result.setOnItemClickListener((p, v, i, id) -> {
            Entry e = adapter.getItem(i); if (e != null) open(e);
        });
        result.setOnItemLongClickListener((p, v, i, id) -> {
            Entry e = adapter.getItem(i); if (e == null) return false; itemMenu(e); return true;
        });
        result.setDividerHeight(dp(1)); result.setKeyboardNavigationCluster(false);
        root.addView(result, new LinearLayout.LayoutParams(MATCH, 0, 1));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) { filter(s.toString()); }
            public void afterTextChanged(Editable e) {}
        });
        search.setOnEditorActionListener((v,id,event) -> {
            if (id != EditorInfo.IME_ACTION_SEARCH) return false;
            hideKeyboard(); return true;
        });
        search.setText(query); search.setSelection(search.length()); filter(query);
        if (keyboard) {
            search.requestFocus(); search.post(() -> {
                if (drawer && search != null && search.hasFocus())
                    getSystemService(InputMethodManager.class).showSoftInput(search, InputMethodManager.SHOW_IMPLICIT);
            });
        }
    }

    private void filter(String q) {
        final String key = SearchOrder.normalize(q);
        adapter.matches.clear();
        for (Entry app : apps) if (SearchOrder.rank(key, app.normalized, app.id) >= 0) adapter.matches.add(app);
        if (!key.isEmpty()) adapter.matches.sort(Comparator.comparingInt(e -> SearchOrder.rank(key, e.normalized, e.id)));
        adapter.notifyDataSetChanged();
    }

    private final class BrowserAdapter extends BaseAdapter {
        final ArrayList<Entry> matches = new ArrayList<>();
        public int getCount() { return Math.max(1, matches.size()); }
        public Entry getItem(int i) { return i >= 0 && i < matches.size() ? matches.get(i) : null; }
        public long getItemId(int i) { return i; }
        public boolean isEnabled(int i) { return getItem(i) != null; }
        public View getView(int i, View old, ViewGroup p) {
            Entry e = getItem(i);
            TextView t = old instanceof TextView ? (TextView)old : label("", 17, FG);
            t.setPadding(dp(12), dp(8), dp(10), dp(8)); t.setMinHeight(dp(52)); t.setGravity(Gravity.CENTER_VERTICAL);
            t.setText(e != null ? e.label : loading ? "Finding apps…" : error ? "App list unavailable." : "No matching apps.");
            t.setTextColor(e == null ? MUTED : FG);
            return t;
        }
    }

    private void hideKeyboard() {
        if (search != null) getSystemService(InputMethodManager.class).hideSoftInputFromWindow(search.getWindowToken(), 0);
    }

    private void open(Entry e) {
        hideKeyboard();
        try { startActivity(Intent.makeMainActivity(e.component)); }
        catch (ActivityNotFoundException | SecurityException ex) {
            Toast.makeText(this, "App is unavailable.", Toast.LENGTH_SHORT).show(); refresh();
        }
    }

    private void itemMenu(Entry e) {
        hideKeyboard();
        boolean pinned = pins.contains(e.key);
        new AlertDialog.Builder(this).setTitle(e.label)
            .setItems(new String[]{pinned ? "Remove from dock" : "Pin to dock", "App info"}, (d, n) -> {
                if (n == 1) {
                    safeStart(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", e.component.getPackageName(), null)));
                } else {
                    if (pinned) pins.remove(e.key);
                    else if (pins.size() >= MAX_PINS) {
                        Toast.makeText(this, "Dock is full. Remove a pin first.", Toast.LENGTH_SHORT).show();
                        return;
                    } else pins.add(e.key);
                    getPreferences(MODE_PRIVATE).edit().putString(pinKey(), String.join("\n", pins)).apply();
                    drawPins();
                }
            }).show();
    }

    private void safeStart(Intent i) {
        try { startActivity(i); }
        catch (ActivityNotFoundException | SecurityException ex) {
            Toast.makeText(this, "Settings shortcut unavailable.", Toast.LENGTH_SHORT).show();
        }
    }

    private void homeSettings() {
        new AlertDialog.Builder(this).setTitle("Default Home app")
                .setMessage("Forma Prototype installs beside your current launcher. Android lets you try it as Home or switch back here. No changes are made unless you choose them.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Open Android settings", (d,n) -> safeStart(new Intent(Settings.ACTION_HOME_SETTINGS)))
                .show();
    }
}
