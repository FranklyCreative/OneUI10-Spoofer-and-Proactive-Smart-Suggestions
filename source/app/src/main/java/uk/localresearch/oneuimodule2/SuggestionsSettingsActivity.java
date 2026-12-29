package uk.localresearch.oneuimodule2;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SeslSwitchBar;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.preference.PreferenceFragmentCompat;

import com.google.android.material.appbar.AppBarLayout;
import com.google.android.material.appbar.CollapsingToolbarLayout;

import java.io.File;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Authentic Samsung One UI 9 (SESL9) settings activity for on-device Proactive Smart Replies.
 * Uses SESL9 collapsing AppBarLayout, Toolbar with up navigation, SeslSwitchBar master toggle,
 * and modular PreferenceFragmentCompat sub-pages with native SESL9 fragment transitions.
 */
public final class SuggestionsSettingsActivity extends AppCompatActivity {

    interface StateObserver {
        void onHostStateChanged();
    }

    private SharedPreferences prefs;
    private AppBarLayout appBar;
    private CollapsingToolbarLayout collapsingToolbar;
    private Toolbar toolbar;
    private SeslSwitchBar switchBar;
    private AiEdgeGlowOverlay aiGlow;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService bgExec = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "suggestions-ui-bg");
        t.setDaemon(true);
        return t;
    });
    private final AtomicBoolean isBusy = new AtomicBoolean(false);

    // Live transient state observed by GemmaModelSubFragment & root summaries
    volatile boolean importActive;
    volatile boolean importIndeterminate;
    volatile int importPercent;
    volatile String importMessage;
    volatile boolean gemmaTestRunning;
    volatile String gemmaTestOutput;

    private String currentSubTitle = null;
    private String currentSubSubtitle = null;
    private boolean openingPage;
    private static final String STATE_SUB_TITLE = "sub_title";
    private static final String STATE_SUB_SUBTITLE = "sub_subtitle";

    private final ActivityResultLauncher<Intent> modelPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result == null || result.getResultCode() != RESULT_OK) return;
                Intent data = result.getData();
                if (data == null || data.getData() == null) return;
                startModelImport(data.getData());
            });

    private final ActivityResultLauncher<String> postPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                toast(granted ? "Suggestion notifications allowed." : "Notification permission not granted.");
                notifyActiveFragment();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        prefs = SuggestionsConfig.prefs(this);
        setContentView(R.layout.activity_suggestions_settings);

        View rootFrameView = findViewById(R.id.suggestions_root_frame);
        View contentHost = findViewById(R.id.suggestions_content_host);
        View fragContainer = findViewById(R.id.suggestions_fragment_container);
        if (rootFrameView != null && contentHost != null && fragContainer != null) {
            ViewCompat.setOnApplyWindowInsetsListener(rootFrameView, (v, insets) -> {
                Insets sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                Insets safeBars = insets.getInsets(
                        WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
                contentHost.setPadding(safeBars.left, safeBars.top, safeBars.right, 0);
                fragContainer.setPadding(0, 0, 0, sysBars.bottom);
                return insets;
            });
            ViewCompat.requestApplyInsets(rootFrameView);
        }

        appBar = findViewById(R.id.suggestions_app_bar);
        collapsingToolbar = findViewById(R.id.suggestions_collapsing_toolbar);
        toolbar = findViewById(R.id.suggestions_toolbar);
        switchBar = findViewById(R.id.suggestions_switch_bar);
        if (appBar != null) {
            appBar.setUseFloatingToolbar(false);
            appBar.seslSetAllowStateToHide(false);
        }

        setSupportActionBar(toolbar);
        ActionBar ab = getSupportActionBar();
        if (ab != null) {
            ab.setDisplayHomeAsUpEnabled(true);
            ab.setHomeButtonEnabled(true);
        }
        toolbar.setNavigationIcon(SubUiStyle.tintedOuiIcon(this, R.drawable.ic_oui_back, R.color.oneui_text_primary));
        toolbar.setNavigationOnClickListener(v -> handleNavigateUp());

        FrameLayout rootFrame = findViewById(R.id.suggestions_root_frame);
        if (rootFrame != null) {
            boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                    == Configuration.UI_MODE_NIGHT_YES;
            aiGlow = new AiEdgeGlowOverlay(this, night);
            rootFrame.addView(aiGlow, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        }

        if (savedInstanceState != null) {
            currentSubTitle = savedInstanceState.getString(STATE_SUB_TITLE);
            currentSubSubtitle = savedInstanceState.getString(STATE_SUB_SUBTITLE);
        }

        if (switchBar != null) {
            switchBar.setSwitchBarText(R.string.switchbar_smart_replies_on, R.string.switchbar_smart_replies_off);
            boolean enabled = prefs.getBoolean(SuggestionsConfig.K_ENABLED, SuggestionsConfig.D_ENABLED);
            switchBar.setCheckedInternal(enabled);
            switchBar.addOnSwitchChangeListener((switchCompat, checked) -> {
                prefs.edit().putBoolean(SuggestionsConfig.K_ENABLED, checked).commit();
                OneUiHaptics.play(switchCompat, checked ? OneUiHaptics.Effect.TOGGLE_ON : OneUiHaptics.Effect.TOGGLE_OFF);
                syncHeaderForCurrentPage();
                notifyActiveFragment();
                if (checked && !hasListenerAccess()) {
                    toast("Turned on. Grant notification access below to start receiving suggestions.");
                }
            });
        }

        // The root and each Smart Replies detail page get a new list on Back or recreation.
        ScrollHeader header = findViewById(R.id.scroll_header);
        header.track(toolbar, appBar);
        FragmentManager manager = getSupportFragmentManager();
        manager.registerFragmentLifecycleCallbacks(new FragmentManager.FragmentLifecycleCallbacks() {
            @Override public void onFragmentViewCreated(FragmentManager fm, Fragment page, View view, Bundle state) {
                if (page.getId() == R.id.suggestions_fragment_container) {
                    followPreferences(header, page);
                }
            }
        }, false);
        followPreferences(header, manager.findFragmentById(R.id.suggestions_fragment_container));
        manager.addOnBackStackChangedListener(() -> {
            openingPage = false;
            syncHeaderForCurrentPage();
        });

        if (savedInstanceState == null) {
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.suggestions_fragment_container, new SuggestionsPrefsFragment(), "root")
                    .commitAllowingStateLoss();
            if (getIntent().getBooleanExtra("show_allowed_apps", false)) {
                pushSubPage(new SuggestionsPrefsFragment.AllowedAppsSubFragment(),
                        "Allowed apps", "Notifications eligible for replies");
            } else if (getIntent().getBooleanExtra("show_gemini_fallback", false)) {
                pushSubPage(new SuggestionsPrefsFragment.GeminiFallbackSubFragment(),
                        "Gemini fallback", "Gemma 4 first \u00b7 Optional Gemini");
            }
        }
        syncHeaderForCurrentPage();

        if (SysUiBridge.inlineEnabled(this)) {
            pingSysUiBridgeAsync();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (currentSubTitle != null) outState.putString(STATE_SUB_TITLE, currentSubTitle);
        if (currentSubSubtitle != null) outState.putString(STATE_SUB_SUBTITLE, currentSubSubtitle);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (switchBar != null) {
            boolean enabled = prefs.getBoolean(SuggestionsConfig.K_ENABLED, SuggestionsConfig.D_ENABLED);
            if (switchBar.isChecked() != enabled) {
                switchBar.setCheckedInternal(enabled);
            }
        }
        syncHeaderForCurrentPage();
        notifyActiveFragment();
    }

    @Override
    protected void onDestroy() {
        bgExec.shutdownNow();
        super.onDestroy();
    }

    @Override
    public boolean onSupportNavigateUp() {
        handleNavigateUp();
        return true;
    }

    private void handleNavigateUp() {
        FragmentManager fm = getSupportFragmentManager();
        if (fm.isStateSaved() || fm.isDestroyed() || isFinishing() || isDestroyed()) return;
        if (openingPage || fm.getBackStackEntryCount() > 0) {
            // A pending push is already queued ahead of this pop.
            fm.popBackStack();
        } else {
            finish();
        }
    }

    void pushSubPage(Fragment fragment, String title, String subtitle) {
        FragmentManager fm = getSupportFragmentManager();
        if (openingPage || fm.isStateSaved() || fm.isDestroyed() || isFinishing() || isDestroyed()) return;
        openingPage = true;
        currentSubTitle = title;
        currentSubSubtitle = subtitle;
        SettingsActivity.pageTransaction(fm, getResources().getConfiguration())
                .replace(R.id.suggestions_fragment_container, fragment, title)
                .addToBackStack(title)
                .commit();
        if (appBar != null) {
            appBar.seslSetExpanded(true);
        }
    }

    void updateSubHeader(String title, String subtitle) {
        if (getSupportFragmentManager().getBackStackEntryCount() > 0) {
            currentSubTitle = title;
            currentSubSubtitle = subtitle;
            applyHeader(title, subtitle, false);
        }
    }

    private static void followPreferences(ScrollHeader header, Fragment page) {
        if (page instanceof PreferenceFragmentCompat && page.getView() != null) {
            header.bind(((PreferenceFragmentCompat) page).getListView());
        }
    }

    private void syncHeaderForCurrentPage() {
        FragmentManager fm = getSupportFragmentManager();
        int count = fm.getBackStackEntryCount();
        if (count == 0) {
            boolean on = prefs.getBoolean(SuggestionsConfig.K_ENABLED, SuggestionsConfig.D_ENABLED);
            String sub = SmartRepliesUiModel.headerSubtitle(this, on, hasListenerAccess());
            applyHeader(getString(R.string.dest_smart_replies), sub, true);
        } else {
            FragmentManager.BackStackEntry top = fm.getBackStackEntryAt(count - 1);
            String title = top.getName() != null ? top.getName() : currentSubTitle;
            String sub = currentSubSubtitle != null ? currentSubSubtitle : getString(R.string.dest_smart_replies);
            applyHeader(title, sub, false);
        }
    }

    private void applyHeader(String title, String subtitle, boolean showSwitchBar) {
        String safeTitle = title != null && !title.isEmpty() ? title : getString(R.string.dest_smart_replies);
        if (collapsingToolbar != null) {
            collapsingToolbar.setTitle(safeTitle);
            collapsingToolbar.seslSetSubtitle(subtitle != null ? subtitle : "");
        }
        if (toolbar != null) {
            toolbar.setTitle(safeTitle);
        }
        ActionBar ab = getSupportActionBar();
        if (ab != null) {
            ab.setTitle(safeTitle);
        }
        if (switchBar != null) {
            switchBar.setVisibility(showSwitchBar ? View.VISIBLE : View.GONE);
        }
    }

    void notifyActiveFragment() {
        Fragment current = getSupportFragmentManager().findFragmentById(R.id.suggestions_fragment_container);
        if (current instanceof StateObserver) {
            ((StateObserver) current).onHostStateChanged();
        }
    }

    void openNotificationAccessSettings() {
        FlavorUiBridge.openNotificationAccessWithDisclosure(this, hasListenerAccess(), () -> {
            try {
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
            } catch (Throwable t) {
                toast("Could not open notification access settings");
            }
        });
    }

    void requestPostNotifications() {
        if (Build.VERSION.SDK_INT >= 33) {
            postPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    boolean hasPostNotificationPermission() {
        if (Build.VERSION.SDK_INT < 33) return true;
        return ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    boolean hasListenerAccess() {
        try {
            ComponentName cn = new ComponentName(this, SuggestionsListenerService.class);
            if (Build.VERSION.SDK_INT >= 27) {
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

    void pingSysUiBridgeAsync() {
        runBg(() -> {
            SysUiBridge.push(getApplicationContext(), null, SysUiPayload.STATE_PING, null, 1500);
            mainHandler.post(() -> {
                if (isFinishing() || isDestroyed()) return;
                notifyActiveFragment();
            });
        });
    }

    void pickModelFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/octet-stream", "*/*"});
        try {
            modelPickerLauncher.launch(i);
        } catch (Throwable t) {
            toast("Could not open the file picker");
        }
    }

    void openGemmaDownloadPage() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(Config.URL_GEMMA_MODEL)));
        } catch (Throwable t) {
            toast("Could not open browser");
        }
    }

    private void startModelImport(final Uri uri) {
        if (!isBusy.compareAndSet(false, true)) {
            OneUiHaptics.play(this, OneUiHaptics.Effect.REJECT);
            toast("A model task is already running. Please wait a moment.");
            return;
        }
        try {
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Throwable ignored) {}

        importActive = true;
        importIndeterminate = true;
        importPercent = 0;
        importMessage = "Copying model into app storage...";
        notifyActiveFragment();

        try {
            bgExec.execute(() -> {
                try {
                    ModelStore.importUri(getApplicationContext(), uri, new ModelStore.Progress() {
                        @Override
                        public void onProgress(long copied, long total) {
                            mainHandler.post(() -> {
                                if (isFinishing() || isDestroyed()) return;
                                if (total > 0) {
                                    int pct = (int) Math.min(100, (copied * 100) / total);
                                    importIndeterminate = false;
                                    importPercent = pct;
                                    importMessage = "Copying " + GemmaRuntime.formatSize(copied)
                                            + " of " + GemmaRuntime.formatSize(total) + " (" + pct + "%)";
                                } else {
                                    importIndeterminate = true;
                                    importMessage = "Copying " + GemmaRuntime.formatSize(copied) + "...";
                                }
                                notifyActiveFragment();
                            });
                        }

                        @Override
                        public void onDone(File file) {
                            mainHandler.post(() -> {
                                if (isFinishing() || isDestroyed()) return;
                                importActive = false;
                                importIndeterminate = false;
                                importPercent = 100;
                                importMessage = "Saved " + file.getName() + " (" + GemmaRuntime.formatSize(file.length()) + ")";
                                OneUiHaptics.play(SuggestionsSettingsActivity.this, OneUiHaptics.Effect.CONFIRM);
                                pulseGlow(AiEdgeGlowOverlay.PulseKind.SETUP);
                                syncHeaderForCurrentPage();
                                notifyActiveFragment();
                                toast("Model imported");
                            });
                        }

                        @Override
                        public void onError(String message) {
                            mainHandler.post(() -> {
                                if (isFinishing() || isDestroyed()) return;
                                importActive = false;
                                importMessage = "Import failed: " + message;
                                OneUiHaptics.play(SuggestionsSettingsActivity.this, OneUiHaptics.Effect.REJECT);
                                notifyActiveFragment();
                                toast("Import failed");
                            });
                        }
                    });
                } finally {
                    isBusy.set(false);
                }
            });
        } catch (Throwable rejected) {
            isBusy.set(false);
            importActive = false;
            importMessage = null;
            notifyActiveFragment();
        }
    }

    void runGemmaBenchmark() {
        if (!isBusy.compareAndSet(false, true)) {
            OneUiHaptics.play(this, OneUiHaptics.Effect.REJECT);
            toast("A model task is already running. Please wait a moment.");
            return;
        }
        gemmaTestRunning = true;
        gemmaTestOutput = "Loading Gemma and running one sample prompt (first load can take 10 to 60 seconds)...";
        notifyActiveFragment();

        try {
            bgExec.execute(() -> {
                String res;
                try {
                    res = GemmaRuntime.test(getApplicationContext());
                } catch (Throwable t) {
                    res = "Test crashed: " + t;
                } finally {
                    isBusy.set(false);
                }
                final String finalRes = res;
                mainHandler.post(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    gemmaTestRunning = false;
                    gemmaTestOutput = finalRes;
                    boolean failed = finalRes != null && (finalRes.startsWith("Test crashed:")
                            || finalRes.contains("NOT ready") || finalRes.contains("Run failed"));
                    OneUiHaptics.play(SuggestionsSettingsActivity.this,
                            failed ? OneUiHaptics.Effect.REJECT : OneUiHaptics.Effect.CONFIRM);
                    syncHeaderForCurrentPage();
                    notifyActiveFragment();
                });
            });
        } catch (Throwable rejected) {
            isBusy.set(false);
            gemmaTestRunning = false;
            notifyActiveFragment();
        }
    }

    void sendLiveTestSuggestion(boolean openSheetImmediately) {
        NotifContext sample = new NotifContext();
        sample.pkg = Config.PKG + ".demo";
        sample.appLabel = "Sample Chat";
        sample.title = "Sam";
        sample.text = "Are we still on for coffee at 3?";
        sample.category = Notification.CATEGORY_MESSAGE;

        int id = SuggestionNotifier.idFor(sample.convKey());
        SuggestionStore.Entry entry = new SuggestionStore.Entry(id);
        SuggestionStore.put(entry);
        SuggestionNotifier.postReplies(
                this,
                entry,
                sample,
                Arrays.asList("Yes, see you at 3!", "Running 10 mins late, still good?", "Sounds great, where shall we meet?"),
                "rules",
                42L);
        entry.isMessage = true;

        OneUiHaptics.play(this, OneUiHaptics.Effect.AI_PULSE);
        notifyActiveFragment();

        if (openSheetImmediately) {
            Intent sheet = new Intent(this, SuggestionSheetActivity.class)
                    .setData(Uri.parse("suggest-sheet:" + entry.id))
                    .putExtra(SuggestionSheetActivity.EXTRA_ID, entry.id);
            startActivity(sheet);
        } else if (!hasPostNotificationPermission()) {
            toast("Test entry created. Allow suggestion notifications to see cards in the shade.");
        } else {
            toast("Live test suggestion posted. Pull down notifications or tap it to preview.");
        }
    }

    void pulseGlow(AiEdgeGlowOverlay.PulseKind kind) {
        if (aiGlow != null) {
            aiGlow.pulseIfEnabled(kind, isEdgeGlowEnabled());
        }
    }

    void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }

    private void runBg(Runnable r) {
        try {
            bgExec.execute(r);
        } catch (Throwable ignored) {}
    }

    @SuppressWarnings("deprecation")
    private boolean isEdgeGlowEnabled() {
        try {
            SharedPreferences sp;
            if (BuildConfig.IS_PLAY_FLAVOR) {
                sp = getSharedPreferences(Config.PREFS, Context.MODE_PRIVATE);
            } else {
                try {
                    sp = getSharedPreferences(Config.PREFS, Context.MODE_WORLD_READABLE);
                } catch (SecurityException e) {
                    sp = getSharedPreferences(Config.PREFS, Context.MODE_PRIVATE);
                }
            }
            return sp.getBoolean(Config.K_EDGE_GLOW, Config.D_EDGE_GLOW);
        } catch (Throwable ignored) {
            return Config.D_EDGE_GLOW;
        }
    }
}
