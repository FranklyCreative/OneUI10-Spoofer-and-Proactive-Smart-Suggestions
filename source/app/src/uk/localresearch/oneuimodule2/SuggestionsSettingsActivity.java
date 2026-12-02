package uk.localresearch.oneuimodule2;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Settings for local proactive suggestions. Off by default. Does not change spoofing. */
public final class SuggestionsSettingsActivity extends Activity {

    private static final int REQ_MODEL = 42;
    private static final int REQ_POST = 43;

    private SharedPreferences prefs;
    private Switch enabled, quiet, onlyCharging;
    private EditText quietStart, quietEnd, maxPerHour, debounceSec;
    private TextView accessNote, modelStatus, progressNote;
    private ProgressBar progress;
    private LinearLayout appList;
    private final List<CheckBox> appBoxes = new ArrayList<>();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = SuggestionsConfig.prefs(this);

        ScrollView sv = new ScrollView(this);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(18);
        l.setPadding(pad, dp(32), pad, dp(32));
        sv.addView(l);
        setContentView(sv);

        title(l, "Proactive suggestions");
        note(l, "Local only. Notification text stays on this phone. Nothing is sent to Google, Gemma servers or anywhere else. This does not change One UI spoofing.");

        enabled = sw(l, "Enable proactive suggestions", prefs.getBoolean(SuggestionsConfig.K_ENABLED, SuggestionsConfig.D_ENABLED));
        note(l, "Off by default. Turn this on, grant notification access, then tick the apps that may be read.");

        header(l, "Notification access");
        accessNote = note(l, accessLabel());
        Button grant = new Button(this);
        grant.setText("Open notification access settings");
        grant.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
            } catch (Throwable t) {
                toast("Could not open notification access settings");
            }
        });
        l.addView(grant);
        if (Build.VERSION.SDK_INT >= 33) {
            Button post = new Button(this);
            post.setText("Allow suggestion notifications");
            post.setOnClickListener(v -> requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, REQ_POST));
            l.addView(post);
        }

        header(l, "Apps that may share notifications");
        note(l, "Only ticked apps are read. The list fills with apps that have posted a notification after access is granted. Unticked means ignored.");
        appList = new LinearLayout(this);
        appList.setOrientation(LinearLayout.VERTICAL);
        l.addView(appList);
        fillAppList();

        header(l, "Quiet hours and limits");
        quiet = sw(l, "Quiet hours", prefs.getBoolean(SuggestionsConfig.K_QUIET, SuggestionsConfig.D_QUIET));
        quietStart = text(l, "Quiet hours start (HH:MM)",
                SuggestionsConfig.formatMinutes(prefs.getInt(SuggestionsConfig.K_QUIET_START, SuggestionsConfig.D_QUIET_START)));
        quietEnd = text(l, "Quiet hours end (HH:MM)",
                SuggestionsConfig.formatMinutes(prefs.getInt(SuggestionsConfig.K_QUIET_END, SuggestionsConfig.D_QUIET_END)));
        maxPerHour = text(l, "Maximum suggestions per hour",
                String.valueOf(prefs.getInt(SuggestionsConfig.K_MAX_PER_HOUR, SuggestionsConfig.D_MAX_PER_HOUR)));
        maxPerHour.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        debounceSec = text(l, "Ignore repeats from the same app and type for this many seconds",
                String.valueOf(prefs.getInt(SuggestionsConfig.K_DEBOUNCE_SEC, SuggestionsConfig.D_DEBOUNCE_SEC)));
        debounceSec.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        onlyCharging = sw(l, "Only suggest while charging",
                prefs.getBoolean(SuggestionsConfig.K_ONLY_CHARGING, SuggestionsConfig.D_ONLY_CHARGING));

        header(l, "Gemma 4 model (optional)");
        modelStatus = note(l, GemmaRuntime.status(this));
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setVisibility(View.GONE);
        l.addView(progress);
        progressNote = note(l, "");
        progressNote.setVisibility(View.GONE);
        Button dl = new Button(this);
        dl.setText("Download Gemma 4 E2B model (opens browser)");
        dl.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(Config.URL_GEMMA_MODEL)));
            } catch (Throwable t) {
                toast("Could not open browser");
            }
        });
        l.addView(dl);
        Button pick = new Button(this);
        pick.setText("Import Gemma .litertlm model from storage");
        pick.setOnClickListener(v -> pickModel());
        l.addView(pick);
        Button del = new Button(this);
        del.setText("Remove imported model");
        del.setOnClickListener(v -> {
            ModelStore.clear(this);
            modelStatus.setText(GemmaRuntime.status(this));
            toast("Model removed");
        });
        l.addView(del);
        note(l, "Use gemma-4-E2B-it.litertlm (about 2.58 GB). Pick it from Downloads; it is copied into app storage. Files over about 5 GB (such as the 12B) are refused. Runs on the GPU first, then CPU. If Gemma fails or takes over 8 seconds, the rules engine is used instead.");
        Button test = new Button(this);
        test.setText("Test Gemma");
        final TextView testOut = note(l, "");
        testOut.setTextIsSelectable(true);
        testOut.setTypeface(Typeface.MONOSPACE);
        test.setOnClickListener(v -> {
            test.setEnabled(false);
            testOut.setText("Loading Gemma and running one sample prompt. The first load can take 10 to 60 seconds…");
            final Handler h = new Handler(Looper.getMainLooper());
            new Thread(() -> {
                String r;
                try { r = GemmaRuntime.test(getApplicationContext()); }
                catch (Throwable t) { r = "Test crashed: " + t; }
                final String res = r;
                h.post(() -> {
                    testOut.setText(res);
                    modelStatus.setText(GemmaRuntime.status(this));
                    test.setEnabled(true);
                });
            }, "gemma-test").start();
        });
        l.addView(test, l.indexOfChild(testOut));
        Button free = new Button(this);
        free.setText("Unload Gemma now (free memory)");
        free.setOnClickListener(v -> { GemmaRuntime.release(); modelStatus.setText(GemmaRuntime.status(this)); toast("Gemma unloaded"); });
        l.addView(free);

        header(l, "Privacy");
        final TextView hookNote = note(l, SysUiBridge.statusText());
        new Thread(() -> {
            SysUiBridge.push(this, null, SysUiPayload.STATE_PING, null, 1500);
            runOnUiThread(() -> hookNote.setText(SysUiBridge.statusText()));
        }).start();
        note(l, "Local only: on. No analytics, no account, no network permission. The model is not downloaded for you and Gemma runs fully on this phone. Screen-reading accessibility is not included.");
        note(l, "Recent suggestion cards stored on this phone: " + SuggestionLog.size(this)
                + " (auto-deleted after "
                + prefs.getInt(SuggestionsConfig.K_RETENTION_DAYS, SuggestionsConfig.D_RETENTION_DAYS)
                + " days).");

        Button save = new Button(this);
        save.setText("Save suggestion settings");
        save.setOnClickListener(v -> save());
        l.addView(save);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (accessNote != null) accessNote.setText(accessLabel());
        fillAppList();
    }

    private void fillAppList() {
        if (appList == null) return;
        appList.removeAllViews();
        appBoxes.clear();
        Set<String> allow = SuggestionsConfig.allowlist(this);
        Set<String> pkgs = SuggestionsConfig.seenApps(this);
        // Also include anything already on the allowlist, even if not seen this session.
        pkgs.addAll(allow);
        if (pkgs.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No apps yet. Grant notification access, then use the phone as normal. Apps will appear here.");
            empty.setTextSize(13);
            appList.addView(empty);
            return;
        }
        PackageManager pm = getPackageManager();
        List<String[]> rows = new ArrayList<>();
        for (String pkg : pkgs) {
            String label = pkg;
            try {
                ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                CharSequence cs = pm.getApplicationLabel(ai);
                if (cs != null && cs.length() > 0) label = cs.toString();
            } catch (Throwable ignored) {}
            rows.add(new String[]{label, pkg});
        }
        Collections.sort(rows, (a, b) -> a[0].compareToIgnoreCase(b[0]));
        for (String[] row : rows) {
            CheckBox c = new CheckBox(this);
            c.setText(row[0] + "\n" + row[1]);
            c.setTag(row[1]);
            c.setChecked(allow.contains(row[1]));
            appList.addView(c);
            appBoxes.add(c);
        }
    }

    private void save() {
        int start = SuggestionsConfig.parseHhMm(quietStart.getText().toString(), SuggestionsConfig.D_QUIET_START);
        int end = SuggestionsConfig.parseHhMm(quietEnd.getText().toString(), SuggestionsConfig.D_QUIET_END);
        int max = parsePositive(maxPerHour.getText().toString(), SuggestionsConfig.D_MAX_PER_HOUR);
        int deb = parsePositive(debounceSec.getText().toString(), SuggestionsConfig.D_DEBOUNCE_SEC);
        Set<String> allow = new HashSet<>();
        for (CheckBox c : appBoxes) {
            if (c.isChecked() && c.getTag() instanceof String) allow.add((String) c.getTag());
        }
        boolean on = enabled.isChecked();
        prefs.edit()
                .putBoolean(SuggestionsConfig.K_ENABLED, on)
                .putBoolean(SuggestionsConfig.K_QUIET, quiet.isChecked())
                .putInt(SuggestionsConfig.K_QUIET_START, start)
                .putInt(SuggestionsConfig.K_QUIET_END, end)
                .putInt(SuggestionsConfig.K_MAX_PER_HOUR, max)
                .putInt(SuggestionsConfig.K_DEBOUNCE_SEC, deb)
                .putBoolean(SuggestionsConfig.K_ONLY_CHARGING, onlyCharging.isChecked())
                .putStringSet(SuggestionsConfig.K_ALLOWLIST, allow)
                .commit();
        if (on && !hasListenerAccess()) {
            toast("Saved, but notification access is still off. Open the access settings to grant it.");
        } else if (on && allow.isEmpty()) {
            toast("Saved. Tick at least one app, or no suggestions will appear.");
        } else {
            toast("Saved.");
        }
    }

    private void pickModel() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/octet-stream", "*/*"});
        try {
            startActivityForResult(i, REQ_MODEL);
        } catch (Throwable t) {
            toast("Could not open the file picker");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_MODEL || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Throwable ignored) {}
        progress.setVisibility(View.VISIBLE);
        progress.setProgress(0);
        progressNote.setVisibility(View.VISIBLE);
        progressNote.setText("Copying model into app storage…");
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> ModelStore.importUri(this, uri, new ModelStore.Progress() {
            @Override public void onProgress(long copied, long total) {
                main.post(() -> {
                    if (total > 0) {
                        int pct = (int) Math.min(100, (copied * 100) / total);
                        progress.setIndeterminate(false);
                        progress.setProgress(pct);
                        progressNote.setText("Copying " + GemmaRuntime.formatSize(copied)
                                + " of " + GemmaRuntime.formatSize(total) + " (" + pct + "%)");
                    } else {
                        progress.setIndeterminate(true);
                        progressNote.setText("Copying " + GemmaRuntime.formatSize(copied) + "…");
                    }
                });
            }
            @Override public void onDone(File file) {
                main.post(() -> {
                    progress.setIndeterminate(false);
                    progress.setProgress(100);
                    progressNote.setText("Saved " + file.getName() + " (" + GemmaRuntime.formatSize(file.length()) + ")");
                    modelStatus.setText(GemmaRuntime.status(SuggestionsSettingsActivity.this));
                    toast("Model imported");
                });
            }
            @Override public void onError(String message) {
                main.post(() -> {
                    progress.setVisibility(View.GONE);
                    progressNote.setText("Import failed: " + message);
                    toast("Import failed");
                });
            }
        }), "model-import").start();
    }

    private boolean hasListenerAccess() {
        try {
            ComponentName cn = new ComponentName(this, SuggestionsListenerService.class);
            if (Build.VERSION.SDK_INT >= 27) {
                // NotificationManager#isNotificationListenerAccessGranted is API 27+
                NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null) return nm.isNotificationListenerAccessGranted(cn);
            }
            String flat = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
            if (flat == null) return false;
            return flat.contains(cn.flattenToString()) || flat.contains(getPackageName());
        } catch (Throwable t) {
            return false;
        }
    }

    private String accessLabel() {
        return hasListenerAccess()
                ? "Notification access: granted."
                : "Notification access: not granted. Suggestions cannot run until you grant it.";
    }

    private static int parsePositive(String s, int fallback) {
        try {
            int v = Integer.parseInt(s.trim());
            return v < 0 ? fallback : v;
        } catch (Throwable t) {
            return fallback;
        }
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    private void title(LinearLayout l, String s) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(24); t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        l.addView(t);
    }

    private void header(LinearLayout l, String s) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(17); t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setPadding(0, dp(20), 0, dp(4));
        l.addView(t);
    }

    private TextView note(LinearLayout l, String s) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(13); t.setPadding(0, dp(4), 0, dp(4));
        l.addView(t);
        return t;
    }

    private Switch sw(LinearLayout l, String s, boolean on) {
        Switch w = new Switch(this);
        w.setText(s); w.setChecked(on); w.setPadding(0, dp(8), 0, dp(8));
        l.addView(w);
        return w;
    }

    private EditText text(LinearLayout l, String label, String v) {
        note(l, label);
        EditText e = new EditText(this);
        e.setText(v);
        l.addView(e);
        return e;
    }
}
