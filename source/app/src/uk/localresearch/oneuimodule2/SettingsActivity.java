package uk.localresearch.oneuimodule2;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.LinkedHashMap;
import java.util.Map;

/** Simple settings screen. Opened from the launcher or from Vector > Modules > settings. */
public final class SettingsActivity extends Activity {

    private SharedPreferences prefs;
    private boolean worldReadable;

    private Switch enabled, sysuiHeadline, modelOn;
    private EditText oneui, sep, aiVersion, model, device, marketName, product;
    private CheckBox features, getprop, aiVersionOn, anyScoped, verbose;
    private TextView updateStatus;
    private Button checkUpdatesBtn;
    private final Map<String, CheckBox> presetBoxes = new LinkedHashMap<>();

    /** Replaced with "true" by the module itself when Vector hooks this app. */
    static boolean isModuleActive() { return false; }

    @Override
    @SuppressWarnings("deprecation")
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            prefs = getSharedPreferences(Config.PREFS, Context.MODE_WORLD_READABLE);
            worldReadable = true;
        } catch (SecurityException e) {
            prefs = getSharedPreferences(Config.PREFS, Context.MODE_PRIVATE);
            worldReadable = false;
        }

        ScrollView sv = new ScrollView(this);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(18);
        l.setPadding(pad, dp(32), pad, dp(32));
        sv.addView(l);
        setContentView(sv);

        String installedVer = installedVersionName();
        title(l, "Features Unlocker v" + installedVer);
        note(l, "Real phone: " + Build.MODEL + " · One UI " + prop("ro.build.version.oneui")
                + " (" + Config.pretty(parse(prop("ro.build.version.oneui"))) + ") · SEP "
                + prop("ro.build.version.sep") + " · SEM_PLATFORM_INT " + semPlatformInt()
                + " · AI " + realAiVersion()
                + " · Headline prop " + prop(Config.PROP_SYSUI_HEADLINE));
        note(l, worldReadable
                ? "Settings sharing: OK (Vector can read these settings)."
                : "Settings sharing: NOT available. Enable this module in Vector, then reopen this screen. Until then hooked apps use the safe defaults.");

        enabled = sw(l, "Master switch (spoof on in ticked apps)", prefs.getBoolean(Config.K_ENABLED, Config.D_ENABLED));

        header(l, "Version values");
        oneui = num(l, "ro.build.version.oneui (100000 = One UI 10.0)", prefs.getInt(Config.K_ONEUI, Config.D_ONEUI));
        sep = num(l, "ro.build.version.sep and Build.VERSION.SEM_PLATFORM_INT (190000 for One UI 10)", prefs.getInt(Config.K_SEP, Config.D_SEP));
        features = cb(l, "Also report One UI feature flags (com.samsung.android.oneui.version.N) up to this version", prefs.getBoolean(Config.K_FEATURES, Config.D_FEATURES));
        getprop = cb(l, "Also answer 'getprop' commands the app runs", prefs.getBoolean(Config.K_GETPROP, Config.D_GETPROP));
        aiVersionOn = cb(l, "Also spoof Samsung AI version (SemFloatingFeature, like Galaxy Labs)", prefs.getBoolean(Config.K_AI_VERSION_ON, Config.D_AI_VERSION_ON));
        aiVersion = num(l, "Samsung AI version (20271 unlocks One UI 10 AI UI flags; sets DISABLE_NATIVE_AI to false)", prefs.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION));

        header(l, "Samsung Headline (System UI pill)");
        sysuiHeadline = sw(l, "Enable Samsung Headline in System UI", prefs.getBoolean(Config.K_SYSUI_HEADLINE, Config.D_SYSUI_HEADLINE));
        note(l, "Enables persist.debug.sysui.headline=true and AI version 20271 inside System UI only, without changing real system properties or One UI version in System UI. Tick System UI in Vector, tap Save, then restart System UI once. Also check Good Lock > QuickStar so ongoing chips are not hidden.");

        header(l, "Device identity (off by default)");
        modelOn = sw(l, "Spoof model as a Galaxy S27", prefs.getBoolean(Config.K_MODEL_ON, Config.D_MODEL_ON));
        model = text(l, "Model (SM-S958B = S27 Ultra)", prefs.getString(Config.K_MODEL, Config.D_MODEL));
        marketName = text(l, "Marketing name (e.g. Galaxy S27 Ultra; leave blank to keep real)", prefs.getString(Config.K_MARKETNAME, Config.D_MARKETNAME));
        marketName.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        device = text(l, "Device codename (lowercase, e.g. m3q; leave blank to keep the real one)", prefs.getString(Config.K_DEVICE, Config.D_DEVICE));
        device.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        product = text(l, "Product name (lowercase, e.g. s3qxxx; leave blank to keep the real one)", prefs.getString(Config.K_PRODUCT, Config.D_PRODUCT));
        product.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        note(l, "Model spoofing can make Samsung Account, Galaxy Store, Wearable, Pay and warranty checks misbehave. Only use it in the test app or Good Lock.");

        header(l, "Apps (tick the same apps in Vector > this module > scope)");
        for (Map.Entry<String, String> e : Config.PRESET_LABELS.entrySet()) {
            String id = e.getKey();
            CheckBox c = cb(l, e.getValue(), prefs.getBoolean(Config.K_PRESET_PREFIX + id, Config.PRESET_DEFAULTS.get(id)));
            presetBoxes.put(id, c);
            note(l, "    " + String.join(", ", Config.PRESETS.get(id)));
        }
        anyScoped = cb(l, "Allow any other app I scope in Vector (not recommended)", prefs.getBoolean(Config.K_ANY_SCOPED, Config.D_ANY_SCOPED));
        note(l, "Always blocked, even if scoped: Android System, System UI, Phone, launcher, Samsung Pay/Wallet, Knox, Samsung Account, Find My Mobile, Google Play services and Play Store.");

        header(l, "Logging");
        verbose = cb(l, "Verbose log (first 5 spoofed reads per value, per app)", prefs.getBoolean(Config.K_VERBOSE, Config.D_VERBOSE));
        note(l, "Look in Vector > Logs for lines starting [OneUI10Spoof], or: adb logcat -s OneUI10Spoof");

        header(l, "Proactive suggestions (optional, off by default)");
        note(l, "Local suggestions from notifications (codes, parcels, calendar, call back, navigate). Does not change spoofing. Uses on-device Gemma 4 once you import the model, with rules as the fallback.");
        Button suggestions = new Button(this);
        suggestions.setText("Proactive suggestion settings");
        suggestions.setOnClickListener(v -> startActivity(new Intent(this, SuggestionsSettingsActivity.class)));
        l.addView(suggestions);

        Button save = new Button(this);
        save.setText("Save");
        save.setOnClickListener(v -> save());
        l.addView(save);

        Button applyRestart = new Button(this);
        applyRestart.setText("Apply & restart scoped apps now");
        applyRestart.setOnClickListener(v -> {
            RestartHelper.RestartPlan plan = RestartHelper.computePlan(null, readSnapshot());
            if (!plan.hasActions()) {
                toast("No scoped apps or System UI toggles are enabled.");
            } else {
                promptRestart(plan);
            }
        });
        l.addView(applyRestart);

        Button reset = new Button(this);
        reset.setText("Reset to safe defaults");
        reset.setOnClickListener(v -> { prefs.edit().clear().commit(); recreate(); });
        l.addView(reset);

        Button open = new Button(this);
        open.setText("Open built-in spoof check");
        open.setOnClickListener(v -> startActivity(new Intent(this, SpoofTestActivity.class)));
        l.addView(open);

        header(l, "Updates, diagnostics and GitHub links");
        note(l, "No background network calls, no accounts, and no analytics. Network access is used only when you tap Check for updates to query GitHub Releases.");
        updateStatus = new TextView(this);
        updateStatus.setText("Installed version: v" + installedVer);
        updateStatus.setTextSize(13);
        updateStatus.setPadding(0, dp(4), 0, dp(4));
        l.addView(updateStatus);

        checkUpdatesBtn = new Button(this);
        checkUpdatesBtn.setText("Check for updates (GitHub OTA)");
        checkUpdatesBtn.setOnClickListener(v -> runUpdateCheck(installedVer));
        l.addView(checkUpdatesBtn);

        Button bugReportBtn = new Button(this);
        bugReportBtn.setText("Collect bug & APK report");
        bugReportBtn.setOnClickListener(v -> runBugReport(installedVer));
        l.addView(bugReportBtn);

        Button latestLink = new Button(this);
        latestLink.setText("Open GitHub Releases (latest)");
        latestLink.setOnClickListener(v -> openUrl(Config.URL_LATEST_RELEASE));
        l.addView(latestLink);

        Button guide = new Button(this);
        guide.setText("Open GitHub setup guide");
        guide.setOnClickListener(v -> openUrl(Config.URL_REPO));
        l.addView(guide);

        Button modelLink = new Button(this);
        modelLink.setText("Download Gemma 4 E2B model (Hugging Face)");
        modelLink.setOnClickListener(v -> openUrl(Config.URL_GEMMA_MODEL));
        l.addView(modelLink);

        note(l, "After saving, force stop each ticked app (Settings > Apps > app > Force stop) and reopen it. Version spoofing only changes what the ticked apps read. It does not install One UI 10 or add new features.");
    }

    private void save() {
        int o = parse(oneui.getText().toString());
        int s = parse(sep.getText().toString());
        if (o < 10000 || o > 990000 || s < 100000 || s > 990000) {
            toast("Values look wrong. Use e.g. 100000 and 190000.");
            return;
        }
        int ai = parse(aiVersion.getText().toString());
        if (aiVersionOn.isChecked() && !Config.validAiVersion(ai)) {
            aiVersion.setError("Use a 5-digit Samsung AI version like 20271 (20200-20999).");
            toast("AI version looks wrong. Use e.g. 20271.");
            return;
        }
        if (!Config.validAiVersion(ai)) ai = Config.D_AI_VERSION;
        String dev = device.getText().toString().trim();
        if (dev.length() > 0 && !Config.validDevice(dev)) {
            device.setError("Lowercase letters, numbers and _ only (e.g. m3q). Leave blank to keep the real one.");
            toast("Device codename not saved: use lowercase letters, numbers and _ only, or leave it blank.");
            return;
        }
        String prod = product.getText().toString().trim();
        if (prod.length() > 0 && !Config.validDevice(prod)) {
            product.setError("Lowercase letters, numbers and _ only (e.g. s3qxxx). Leave blank to keep the real one.");
            toast("Product name not saved: use lowercase letters, numbers and _ only, or leave it blank.");
            return;
        }
        RestartHelper.PrefsSnapshot before = readSnapshot();
        SharedPreferences.Editor e = prefs.edit()
                .putBoolean(Config.K_ENABLED, enabled.isChecked())
                .putInt(Config.K_ONEUI, o)
                .putInt(Config.K_SEP, s)
                .putBoolean(Config.K_FEATURES, features.isChecked())
                .putBoolean(Config.K_GETPROP, getprop.isChecked())
                .putBoolean(Config.K_AI_VERSION_ON, aiVersionOn.isChecked())
                .putInt(Config.K_AI_VERSION, ai)
                .putBoolean(Config.K_SYSUI_HEADLINE, sysuiHeadline.isChecked())
                .putBoolean(Config.K_MODEL_ON, modelOn.isChecked())
                .putString(Config.K_MODEL, model.getText().toString().trim())
                .putString(Config.K_MARKETNAME, marketName.getText().toString().trim())
                .putString(Config.K_DEVICE, dev)
                .putString(Config.K_PRODUCT, prod)
                .putBoolean(Config.K_ANY_SCOPED, anyScoped.isChecked())
                .putBoolean(Config.K_VERBOSE, verbose.isChecked());
        for (Map.Entry<String, CheckBox> c : presetBoxes.entrySet()) {
            e.putBoolean(Config.K_PRESET_PREFIX + c.getKey(), c.getValue().isChecked());
        }
        e.commit();
        RestartHelper.RestartPlan plan = RestartHelper.computePlan(before, readSnapshot());
        if (plan.hasActions()) {
            promptRestart(plan);
        } else {
            toast("Saved.");
        }
    }

    private RestartHelper.PrefsSnapshot readSnapshot() {
        Map<String, Boolean> presetMap = new LinkedHashMap<>();
        for (Map.Entry<String, Boolean> e : Config.PRESET_DEFAULTS.entrySet()) {
            presetMap.put(e.getKey(), prefs.getBoolean(Config.K_PRESET_PREFIX + e.getKey(), Boolean.TRUE.equals(e.getValue())));
        }
        return new RestartHelper.PrefsSnapshot(
                prefs.getBoolean(Config.K_ENABLED, Config.D_ENABLED),
                prefs.getInt(Config.K_ONEUI, Config.D_ONEUI),
                prefs.getInt(Config.K_SEP, Config.D_SEP),
                prefs.getBoolean(Config.K_FEATURES, Config.D_FEATURES),
                prefs.getBoolean(Config.K_GETPROP, Config.D_GETPROP),
                prefs.getBoolean(Config.K_AI_VERSION_ON, Config.D_AI_VERSION_ON),
                prefs.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION),
                prefs.getBoolean(Config.K_SYSUI_HEADLINE, Config.D_SYSUI_HEADLINE),
                prefs.getBoolean(Config.K_MODEL_ON, Config.D_MODEL_ON),
                prefs.getString(Config.K_MODEL, Config.D_MODEL),
                prefs.getString(Config.K_MARKETNAME, Config.D_MARKETNAME),
                prefs.getString(Config.K_DEVICE, Config.D_DEVICE),
                prefs.getString(Config.K_PRODUCT, Config.D_PRODUCT),
                prefs.getBoolean(Config.K_ANY_SCOPED, Config.D_ANY_SCOPED),
                presetMap
        );
    }

    private void promptRestart(final RestartHelper.RestartPlan plan) {
        new AlertDialog.Builder(this)
                .setTitle("Restart to apply changes?")
                .setMessage(plan.describeForUser()
                        + "\n\nGrant root (KernelSU / Magisk) if prompted. Apply these resets automatically now?")
                .setPositiveButton("Yes, restart now", (d, w) -> {
                    toast("Applying resets...");
                    new Thread(() -> {
                        final RestartHelper.ExecResult res = RestartHelper.executeWithRoot(plan);
                        runOnUiThread(() -> {
                            if (isFinishing() || isDestroyed()) return;
                            if (res.rootAvailable) {
                                toast(res.message);
                            } else {
                                new AlertDialog.Builder(this)
                                        .setTitle("Root permission needed")
                                        .setMessage(res.message)
                                        .setPositiveButton("OK", null)
                                        .show();
                            }
                        });
                    }, "auto-restart").start();
                })
                .setNegativeButton("No, later", (d, w) ->
                        toast("Saved. Force-stop ticked apps (and restart System UI if changed) to apply."))
                .show();
    }

    private long installedVersionCode() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            if (pi != null) return pi.getLongVersionCode();
        } catch (Throwable ignored) {}
        return 18L;
    }

    private void runBugReport(final String installedVer) {
        toast("Collecting diagnostic and APK report...");
        final long code = installedVersionCode();
        new Thread(() -> {
            final String report = BugReportCollector.collect(
                    getApplicationContext(), installedVer, code, worldReadable, isModuleActive(), prefs);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                ScrollView sv = new ScrollView(this);
                TextView tv = new TextView(this);
                tv.setText(report);
                tv.setTextSize(12);
                tv.setTypeface(Typeface.MONOSPACE);
                tv.setTextIsSelectable(true);
                tv.setPadding(dp(16), dp(12), dp(16), dp(12));
                sv.addView(tv);
                new AlertDialog.Builder(this)
                        .setTitle("Bug & APK Report (review before sharing)")
                        .setView(sv)
                        .setPositiveButton("Copy", (d, w) -> {
                            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                            if (cm != null) {
                                cm.setPrimaryClip(ClipData.newPlainText("Features Unlocker Report", report));
                                toast("Report copied to clipboard");
                            }
                        })
                        .setNeutralButton("Share...", (d, w) -> {
                            Intent send = new Intent(Intent.ACTION_SEND);
                            send.setType("text/plain");
                            send.putExtra(Intent.EXTRA_SUBJECT, "Features Unlocker v" + installedVer + " diagnostic report");
                            send.putExtra(Intent.EXTRA_TEXT, report);
                            startActivity(Intent.createChooser(send, "Share diagnostic report"));
                        })
                        .setNegativeButton("GitHub Issue", (d, w) -> {
                            String issueTitle = "Report: " + Build.MODEL + " (v" + installedVer + ")";
                            openUrl(BugReportCollector.buildGitHubIssueUrl(issueTitle, report));
                        })
                        .show();
            });
        }, "bug-report-collect").start();
    }

    // ---- helpers ----
    private static String prop(String key) {
        try {
            Process p = new ProcessBuilder("/system/bin/getprop", key).start();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String s = r.readLine();
                return s == null || s.isEmpty() ? "unset" : s.trim();
            } finally { p.destroy(); }
        } catch (Throwable t) { return "?"; }
    }

    private static String semPlatformInt() {
        try { return String.valueOf(Build.VERSION.class.getField("SEM_PLATFORM_INT").getInt(null)); }
        catch (Throwable t) { return "n/a"; }
    }

    private static String realAiVersion() {
        try {
            Class<?> cls = Class.forName("com.samsung.android.feature.SemFloatingFeature");
            Object inst = cls.getMethod("getInstance").invoke(null);
            Object v = cls.getMethod("getInt", String.class).invoke(inst, Config.FF_AI_VERSION);
            return String.valueOf(v);
        } catch (Throwable t) {
            return "n/a";
        }
    }

    private String installedVersionName() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            if (pi != null && pi.versionName != null && !pi.versionName.trim().isEmpty()) {
                return pi.versionName.trim();
            }
        } catch (Throwable ignored) {}
        return "2.16";
    }

    private void runUpdateCheck(final String installedVer) {
        if (checkUpdatesBtn != null) checkUpdatesBtn.setEnabled(false);
        if (updateStatus != null) updateStatus.setText("Checking GitHub Releases...");
        new Thread(() -> {
            final UpdateChecker.CheckResult res = UpdateChecker.fetchLatestRelease();
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (checkUpdatesBtn != null) checkUpdatesBtn.setEnabled(true);
                if (res.info == null) {
                    String err = res.error != null ? res.error : "Unknown update error";
                    if (updateStatus != null) updateStatus.setText(err);
                    new AlertDialog.Builder(this)
                            .setTitle("Update check failed")
                            .setMessage(err + "\n\nYou can still open GitHub Releases in your browser.")
                            .setPositiveButton("Open GitHub Releases", (d, w) -> openUrl(Config.URL_LATEST_RELEASE))
                            .setNegativeButton("Close", null)
                            .show();
                    return;
                }
                final UpdateChecker.ReleaseInfo info = res.info;
                if (UpdateChecker.isNewer(installedVer, info.tagName)) {
                    if (updateStatus != null) updateStatus.setText("Update available: " + info.tagName);
                    StringBuilder msg = new StringBuilder();
                    msg.append("Installed: v").append(installedVer).append("\n");
                    msg.append("Latest: ").append(info.tagName).append("\n\n");
                    if (info.notes != null && !info.notes.isEmpty()) {
                        msg.append(info.notes).append("\n\n");
                    }
                    msg.append("Remember: restart System UI once after updating if System UI is scoped in Vector.");
                    final String dlUrl = info.apkDownloadUrl != null ? info.apkDownloadUrl : info.htmlUrl;
                    new AlertDialog.Builder(this)
                            .setTitle("Update available: " + info.tagName)
                            .setMessage(msg.toString())
                            .setPositiveButton("Download APK", (d, w) -> openUrl(dlUrl))
                            .setNeutralButton("Release page", (d, w) -> openUrl(info.htmlUrl))
                            .setNegativeButton("Later", null)
                            .show();
                } else {
                    if (updateStatus != null) {
                        updateStatus.setText("Up to date (installed v" + installedVer + ", latest " + info.tagName + ").");
                    }
                    toast("You are on the latest version (" + info.tagName + ").");
                }
            });
        }, "ota-update-check").start();
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Throwable t) {
            toast("Could not open browser");
        }
    }

    private static int parse(String s) {
        try { return Integer.parseInt(s.trim()); } catch (Throwable t) { return -1; }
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

    private void note(LinearLayout l, String s) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(13); t.setPadding(0, dp(4), 0, dp(4));
        l.addView(t);
    }

    private Switch sw(LinearLayout l, String s, boolean on) {
        Switch w = new Switch(this);
        w.setText(s); w.setChecked(on); w.setPadding(0, dp(8), 0, dp(8));
        l.addView(w);
        return w;
    }

    private CheckBox cb(LinearLayout l, String s, boolean on) {
        CheckBox c = new CheckBox(this);
        c.setText(s); c.setChecked(on);
        l.addView(c);
        return c;
    }

    private EditText num(LinearLayout l, String label, int v) {
        note(l, label);
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setText(String.valueOf(v));
        l.addView(e);
        return e;
    }

    private EditText text(LinearLayout l, String label, String v) {
        note(l, label);
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        e.setText(v);
        l.addView(e);
        return e;
    }
}
