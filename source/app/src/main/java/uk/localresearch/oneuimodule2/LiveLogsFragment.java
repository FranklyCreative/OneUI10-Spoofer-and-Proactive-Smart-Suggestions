package uk.localresearch.oneuimodule2;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.AppCompatButton;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.DividerItemDecoration;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Dedicated One UI 9.5 Module Logs sub-page.
 * Defaults to a clean structured RecyclerView (timestamp, friendly source, short summary,
 * tap to inspect raw entry + copy) with toggleable Raw mode, Pause/Resume live updates,
 * new-entries indicator while paused, search/filter, opt-in root logcat, and sanitised export.
 */
public final class LiveLogsFragment extends Fragment {

    private static final long LIVE_POLL_INTERVAL_MS = 4000L;

    private String filterMode = "all";
    private String searchQuery = "";
    private boolean useRoot = false;
    private boolean rawMode = false;
    private boolean paused = false;
    private int pendingNewCount = 0;

    private List<String> displayedLines = new ArrayList<>();
    private List<String> bufferedLines = null;
    private String renderedRawText = "";
    private final AtomicInteger loadGen = new AtomicInteger(0);
    private final Handler pollHandler = new Handler(Looper.getMainLooper());
    private final Runnable pollTask = new Runnable() {
        @Override
        public void run() {
            if (!isAdded() || !isResumed() || isHidden()) return;
            loadLogs(true);
            pollHandler.postDelayed(this, LIVE_POLL_INTERVAL_MS);
        }
    };

    private AppCompatButton btnAll;
    private AppCompatButton btnSpoof;
    private AppCompatButton btnErrors;
    private AppCompatButton btnMode;
    private AppCompatButton btnPause;
    private AppCompatButton btnNewEntries;
    private View structuredCard;
    private View rawCard;
    private TextView statusBar;
    private TextView emptyView;
    private View emptyScroll;
    private RecyclerView recycler;
    private TextView rawOutputView;
    private LogAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_live_logs, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (savedInstanceState != null) {
            filterMode = savedInstanceState.getString("filter", "all");
            rawMode = savedInstanceState.getBoolean("raw");
            paused = savedInstanceState.getBoolean("paused");
        }
        btnAll = view.findViewById(R.id.btn_log_all);
        btnSpoof = view.findViewById(R.id.btn_log_spoof);
        btnErrors = view.findViewById(R.id.btn_log_errors);
        btnMode = view.findViewById(R.id.btn_log_mode);
        btnPause = view.findViewById(R.id.btn_log_pause);
        btnNewEntries = view.findViewById(R.id.btn_log_new_entries);
        AppCompatButton btnExport = view.findViewById(R.id.btn_log_export);
        structuredCard = view.findViewById(R.id.logs_structured_card);
        rawCard = view.findViewById(R.id.logs_raw_card);
        statusBar = view.findViewById(R.id.logs_status_bar);
        emptyView = view.findViewById(R.id.logs_empty_view);
        emptyScroll = view.findViewById(R.id.logs_empty_scroll);
        rawOutputView = view.findViewById(R.id.logs_output);

        RecyclerView rv = view.findViewById(R.id.logs_recycler);
        recycler = rv;
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        rv.addItemDecoration(new DividerItemDecoration(requireContext(), DividerItemDecoration.VERTICAL));
        adapter = new LogAdapter(this::showEntryDetailDialog);
        rv.setAdapter(adapter);

        EditText searchInput = view.findViewById(R.id.logs_search_input);
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                searchQuery = s == null ? "" : s.toString().trim();
                renderCurrentLines();
            }
        });

        btnAll.setOnClickListener(v -> selectFilter("all", v));
        btnSpoof.setOnClickListener(v -> selectFilter("spoof", v));
        btnErrors.setOnClickListener(v -> selectFilter("errors", v));

        SeslDesignHelper.applySecondaryPill(btnMode);
        btnMode.setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.TICK);
            rawMode = !rawMode;
            syncModeViews();
        });

        SeslDesignHelper.applySecondaryPill(btnPause);
        btnPause.setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.TICK);
            paused = !paused;
            if (!paused && bufferedLines != null) {
                displayedLines = bufferedLines;
                bufferedLines = null;
                pendingNewCount = 0;
            }
            renderCurrentLines();
            syncPauseViews();
        });

        SeslDesignHelper.applyPrimaryPill(btnNewEntries);
        btnNewEntries.setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
            paused = false;
            if (bufferedLines != null) {
                displayedLines = bufferedLines;
                bufferedLines = null;
            }
            pendingNewCount = 0;
            syncPauseViews();
            renderCurrentLines();
        });

        SeslDesignHelper.applySecondaryPill(btnExport);
        btnExport.setOnClickListener(v -> exportSanitisedLogs(v));

        View rootRow = view.findViewById(R.id.logs_root_row);
        SwitchCompat rootSwitch = view.findViewById(R.id.switch_log_root);
        // Framework state restoration must not opt in to a privileged log read.
        rootSwitch.setSaveEnabled(false);
        if (BuildConfig.IS_PLAY_FLAVOR || !RootLogBridge.isRootLogSupported()) {
            useRoot = false;
            if (btnSpoof != null) btnSpoof.setVisibility(View.GONE);
            if (rootRow != null) rootRow.setVisibility(View.GONE);
        } else {
            rootSwitch.setChecked(useRoot);
            rootSwitch.setOnCheckedChangeListener((btn, checked) -> {
                OneUiHaptics.play(btn, checked ? OneUiHaptics.Effect.TOGGLE_ON : OneUiHaptics.Effect.TOGGLE_OFF);
                useRoot = checked;
                paused = false;
                pendingNewCount = 0;
                bufferedLines = null;
                syncPauseViews();
                loadLogs(false);
            });
            rootRow.setOnClickListener(v -> rootSwitch.toggle());
        }

        updateFilterButtonStyles();
        syncModeViews();
        syncPauseViews();
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("filter", filterMode);
        out.putBoolean("raw", rawMode);
        out.putBoolean("paused", paused);
    }

    private void updatePolling() {
        pollHandler.removeCallbacks(pollTask);
        loadGen.incrementAndGet();
        if (!isResumed() || isHidden() || getView() == null) return;
        loadLogs(paused && !displayedLines.isEmpty());
        pollHandler.postDelayed(pollTask, LIVE_POLL_INTERVAL_MS);
    }

    @Override public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        updatePolling();
    }

    @Override
    public void onResume() {
        super.onResume();
        updatePolling();
    }

    @Override
    public void onPause() {
        pollHandler.removeCallbacks(pollTask);
        loadGen.incrementAndGet();
        super.onPause();
    }

    private void selectFilter(String mode, View v) {
        if (mode.equals(filterMode)) return;
        OneUiHaptics.play(v, OneUiHaptics.Effect.TICK);
        filterMode = mode;
        paused = false;
        pendingNewCount = 0;
        bufferedLines = null;
        updateFilterButtonStyles();
        syncPauseViews();
        loadLogs(false);
    }

    private void updateFilterButtonStyles() {
        styleFilterButton(btnAll, "all".equals(filterMode));
        styleFilterButton(btnSpoof, "spoof".equals(filterMode));
        styleFilterButton(btnErrors, "errors".equals(filterMode));
    }

    private void styleFilterButton(AppCompatButton btn, boolean active) {
        if (btn == null || !isAdded()) return;
        if (active) SeslDesignHelper.applyPrimaryPill(btn);
        else SeslDesignHelper.applySecondaryPill(btn);
    }

    private void syncModeViews() {
        if (btnMode != null) {
            btnMode.setText(rawMode ? R.string.logs_mode_structured : R.string.logs_mode_raw);
        }
        if (structuredCard != null) structuredCard.setVisibility(rawMode ? View.GONE : View.VISIBLE);
        if (rawCard != null) rawCard.setVisibility(rawMode ? View.VISIBLE : View.GONE);
    }

    private void syncPauseViews() {
        if (btnPause != null) {
            btnPause.setText(paused ? R.string.logs_resume : R.string.logs_pause);
        }
        if (btnNewEntries != null) {
            if (paused && pendingNewCount > 0) {
                btnNewEntries.setVisibility(View.VISIBLE);
                btnNewEntries.setText(pendingNewCount + " new "
                        + (pendingNewCount == 1 ? "entry" : "entries") + " \u00b7 Tap to show");
            } else {
                btnNewEntries.setVisibility(View.GONE);
            }
        }
    }

    private void loadLogs(final boolean isPoll) {
        if (!(getActivity() instanceof SettingsHost)) return;
        SettingsHost h = (SettingsHost) getActivity();
        final String mode = filterMode;
        final boolean root = useRoot;
        final int gen = loadGen.incrementAndGet();
        if (!isPoll && statusBar != null) {
            statusBar.setText(root ? "Loading sanitised root logs..." : "Loading sanitised app logs...");
        }
        h.runBackground(() -> {
            final List<String> lines = BugReportCollector.collectFilteredLogs(mode, root);
            if (gen == loadGen.get()) {
                pollHandler.post(() -> {
                    if (!isResumed() || isHidden() || gen != loadGen.get()) return;
                    List<String> incoming = lines != null ? lines : new ArrayList<>();
                    if (paused && isPoll) {
                        int delta = Math.max(0, incoming.size() - displayedLines.size());
                        if (delta == 0 && !incoming.equals(displayedLines)) {
                            delta = 1;
                        }
                        if (delta > 0) {
                            bufferedLines = incoming;
                            pendingNewCount = delta;
                            syncPauseViews();
                        }
                        return;
                    }
                    displayedLines = incoming;
                    bufferedLines = null;
                    pendingNewCount = 0;
                    syncPauseViews();
                    renderCurrentLines();
                });
            }
        });
    }

    private void renderCurrentLines() {
        String q = searchQuery == null ? "" : searchQuery.toLowerCase(Locale.ROOT);
        List<String> matched = new ArrayList<>();
        for (String line : displayedLines) {
            if (q.isEmpty() || line.toLowerCase(Locale.ROOT).contains(q)) {
                matched.add(line);
            }
        }

        List<LogEntryParser.Entry> entries = LogEntryParser.parseAll(matched);
        if (adapter != null) {
            adapter.submit(entries);
        }

        if (statusBar != null) {
            String src = useRoot ? "root logcat" : "app buffer";
            statusBar.setText(entries.size() + (entries.size() == 1 ? " entry" : " entries")
                    + " \u00b7 " + src + (paused ? " \u00b7 Paused" : " \u00b7 Live"));
        }

        if (emptyView != null) {
            recycler.setVisibility(entries.isEmpty() ? View.GONE : View.VISIBLE);
            emptyScroll.setVisibility(entries.isEmpty() ? View.VISIBLE : View.GONE);
            if (entries.isEmpty()) {
                String tip = !BuildConfig.IS_PLAY_FLAVOR
                        ? "\n\nTip: Enable Verbose hook log in Tools, open a scoped Samsung app, and check back here."
                        : "\n\nApp-sandbox logs are privacy-redacted and stay on your phone.";
                emptyView.setText("No matching log entries for \"" + filterMode + "\""
                        + (q.isEmpty() ? "." : (" matching \"" + searchQuery + "\".")) + tip);
            }
        }

        StringBuilder sb = new StringBuilder();
        for (String line : matched) {
            sb.append(line).append("\n");
        }
        renderedRawText = sb.toString();
        if (rawOutputView != null) {
            rawOutputView.setText(renderedRawText.isEmpty() ? "No matching sanitised lines." : renderedRawText);
        }
    }

    private void showEntryDetailDialog(LogEntryParser.Entry entry) {
        if (!isAdded() || !(getActivity() instanceof SettingsHost)) return;
        SettingsHost h = (SettingsHost) getActivity();
        OneUiHaptics.play(requireView(), OneUiHaptics.Effect.TAP);
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext())
                .setTitle(entry.source + (entry.timestamp.isEmpty() ? "" : (" \u00b7 " + entry.timestamp)))
                .setMessage(entry.rawLine)
                .setPositiveButton(R.string.logs_copy_entry, (d, w) ->
                        h.copyToClipboard("Module log entry", entry.rawLine, "Log entry copied."))
                .setNegativeButton(getString(R.string.ui_common_coffee_close), null));
    }

    private void exportSanitisedLogs(View anchor) {
        if (!(getActivity() instanceof SettingsHost)) return;
        SettingsHost h = (SettingsHost) getActivity();
        if (renderedRawText == null || renderedRawText.trim().isEmpty()) {
            OneUiHaptics.play(anchor, OneUiHaptics.Effect.REJECT);
            h.showToast(getString(R.string.ui_no_log_lines_to_export_yet));
            return;
        }
        OneUiHaptics.play(anchor, OneUiHaptics.Effect.TAP);
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext())
                .setTitle(getString(R.string.ui_export_sanitised_logs))
                .setMessage(getString(R.string.ui_all_exported_logs_are_privacy_redacted_and))
                .setPositiveButton(getString(R.string.ui_copy_all), (d, w) ->
                        h.copyToClipboard("OneUi Pro Logs", renderedRawText, "Sanitised logs copied."))
                .setNeutralButton(getString(R.string.ui_share), (d, w) -> {
                    Intent send = new Intent(Intent.ACTION_SEND);
                    send.setType("text/plain");
                    send.putExtra(Intent.EXTRA_SUBJECT, "OneUi Pro sanitised logs");
                    send.putExtra(Intent.EXTRA_TEXT, renderedRawText);
                    startActivity(Intent.createChooser(send, "Share sanitised logs"));
                })
                .setNegativeButton(getString(R.string.ui_cancel), null));
    }

    private static final class LogAdapter extends RecyclerView.Adapter<LogAdapter.VH> {
        interface OnEntryClick {
            void onClick(LogEntryParser.Entry entry);
        }

        private final List<LogEntryParser.Entry> items = new ArrayList<>();
        private final OnEntryClick listener;

        LogAdapter(OnEntryClick listener) {
            this.listener = listener;
        }

        void submit(List<LogEntryParser.Entry> next) {
            items.clear();
            if (next != null) items.addAll(next);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_log_entry, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            LogEntryParser.Entry e = items.get(position);
            h.source.setText(e.source);
            int srcColor = e.isError()
                    ? ContextCompat.getColor(h.itemView.getContext(), R.color.oneui_error)
                    : (e.isWarning()
                    ? ContextCompat.getColor(h.itemView.getContext(), R.color.oneui_warning)
                    : ContextCompat.getColor(h.itemView.getContext(), R.color.oneui_text_primary));
            h.source.setTextColor(srcColor);
            h.time.setText(e.timestamp);
            h.time.setVisibility(e.timestamp.isEmpty() ? View.GONE : View.VISIBLE);
            h.summary.setText(e.summary);
            h.itemView.setOnClickListener(v -> listener.onClick(e));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static final class VH extends RecyclerView.ViewHolder {
            final TextView source;
            final TextView time;
            final TextView summary;

            VH(View itemView) {
                super(itemView);
                source = itemView.findViewById(R.id.log_entry_source);
                time = itemView.findViewById(R.id.log_entry_time);
                summary = itemView.findViewById(R.id.log_entry_summary);
            }
        }
    }
}
