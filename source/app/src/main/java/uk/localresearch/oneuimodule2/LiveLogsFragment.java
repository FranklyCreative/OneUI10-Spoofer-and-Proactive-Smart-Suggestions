package uk.localresearch.oneuimodule2;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatButton;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Dedicated SESL9 Live Module Logs sub-page.
 * Supports real-time text search, All / Spoof / Errors filter modes, opt-in root logcat, and 1-tap copy.
 */
public final class LiveLogsFragment extends Fragment {

    private String filterMode = "all";
    private String searchQuery = "";
    private boolean useRoot = false;
    private List<String> latestLines = new ArrayList<>();
    private String renderedText = "";
    private final AtomicInteger loadGen = new AtomicInteger(0);

    private AppCompatButton btnAll;
    private AppCompatButton btnSpoof;
    private AppCompatButton btnErrors;
    private TextView outputView;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_live_logs, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        btnAll = view.findViewById(R.id.btn_log_all);
        btnSpoof = view.findViewById(R.id.btn_log_spoof);
        btnErrors = view.findViewById(R.id.btn_log_errors);
        outputView = view.findViewById(R.id.logs_output);

        EditText searchInput = view.findViewById(R.id.logs_search_input);
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                searchQuery = s == null ? "" : s.toString().trim();
                renderLines();
            }
        });

        btnAll.setOnClickListener(v -> selectFilter("all", v));
        btnSpoof.setOnClickListener(v -> selectFilter("spoof", v));
        btnErrors.setOnClickListener(v -> selectFilter("errors", v));

        View rootRow = view.findViewById(R.id.logs_root_row);
        SwitchCompat rootSwitch = view.findViewById(R.id.switch_log_root);
        if (BuildConfig.IS_PLAY_FLAVOR || !RootLogBridge.isRootLogSupported()) {
            useRoot = false;
            if (btnSpoof != null) btnSpoof.setVisibility(View.GONE);
            if (rootRow != null) rootRow.setVisibility(View.GONE);
        } else {
            rootSwitch.setChecked(useRoot);
            rootSwitch.setOnCheckedChangeListener((btn, checked) -> {
                OneUiHaptics.play(btn, checked ? OneUiHaptics.Effect.TOGGLE_ON : OneUiHaptics.Effect.TOGGLE_OFF);
                useRoot = checked;
                loadLogs();
            });
            rootRow.setOnClickListener(v -> rootSwitch.toggle());
        }

        View refreshBtn = view.findViewById(R.id.btn_log_refresh);
        SeslDesignHelper.applyPrimaryPill(refreshBtn);
        refreshBtn.setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
            loadLogs();
        });

        View copyBtn = view.findViewById(R.id.btn_log_copy);
        SeslDesignHelper.applySecondaryPill(copyBtn);
        copyBtn.setOnClickListener(v -> {
            if (!(getActivity() instanceof SettingsHost)) return;
            SettingsHost h = (SettingsHost) getActivity();
            if (renderedText == null || renderedText.trim().isEmpty()) {
                OneUiHaptics.play(v, OneUiHaptics.Effect.REJECT);
                h.showToast("No log lines to copy yet.");
                return;
            }
            OneUiHaptics.play(v, OneUiHaptics.Effect.CONFIRM);
            h.copyToClipboard("Features Unlocker Logs", renderedText, "Sanitized logs copied to clipboard.");
        });

        updateFilterButtonStyles();
        loadLogs();
    }

    private void selectFilter(String mode, View v) {
        if (mode.equals(filterMode)) return;
        OneUiHaptics.play(v, OneUiHaptics.Effect.TICK);
        filterMode = mode;
        updateFilterButtonStyles();
        loadLogs();
    }

    private void updateFilterButtonStyles() {
        styleFilterButton(btnAll, "all".equals(filterMode));
        styleFilterButton(btnSpoof, "spoof".equals(filterMode));
        styleFilterButton(btnErrors, "errors".equals(filterMode));
    }

    private void styleFilterButton(AppCompatButton btn, boolean active) {
        if (btn == null || !isAdded()) return;
        if (active) {
            SeslDesignHelper.applyPrimaryPill(btn);
        } else {
            SeslDesignHelper.applySecondaryPill(btn);
        }
    }

    private void loadLogs() {
        if (!(getActivity() instanceof SettingsHost)) return;
        SettingsHost h = (SettingsHost) getActivity();
        final String mode = filterMode;
        final boolean root = useRoot;
        final int gen = loadGen.incrementAndGet();
        if (outputView != null) {
            outputView.setText(root ? "Loading root logs (sanitized)..." : "Loading app logs (sanitized)...");
        }
        h.runBackground(() -> {
            final List<String> lines = BugReportCollector.collectFilteredLogs(mode, root);
            if (getActivity() != null) {
                getActivity().runOnUiThread(() -> {
                    if (!isAdded() || gen != loadGen.get()) return;
                    latestLines = lines != null ? lines : new ArrayList<>();
                    renderLines();
                });
            }
        });
    }

    private void renderLines() {
        if (outputView == null) return;
        String q = searchQuery == null ? "" : searchQuery.toLowerCase(Locale.ROOT);
        List<String> matched = new ArrayList<>();
        for (String line : latestLines) {
            if (q.isEmpty() || line.toLowerCase(Locale.ROOT).contains(q)) {
                matched.add(line);
            }
        }
        StringBuilder sb = new StringBuilder();
        if (matched.isEmpty()) {
            sb.append("No matching log lines for filter \"").append(filterMode).append("\"");
            if (!q.isEmpty()) sb.append(" + search \"").append(searchQuery).append("\"");
            sb.append(useRoot ? " (root logcat)." : " (app buffer).");
            if (!BuildConfig.IS_PLAY_FLAVOR) {
                sb.append("\n\nTip: Enable Verbose hook log in Tools, open a scoped Samsung app, then tap Refresh.");
                if (!useRoot) {
                    sb.append(" For target-app crash traces or hook lines, toggle Include root logs above.");
                }
            } else {
                sb.append("\n\nApp-sandbox logs are privacy-redacted and stay strictly on your device.");
            }
        } else {
            sb.append("Showing ").append(matched.size())
                    .append(" sanitized line").append(matched.size() == 1 ? "" : "s")
                    .append(" (filter: ").append(filterMode)
                    .append(useRoot ? ", root" : ", app buffer").append(")\n\n");
            for (String line : matched) {
                sb.append(line).append("\n");
            }
        }
        renderedText = sb.toString();
        outputView.setText(renderedText);
    }
}
