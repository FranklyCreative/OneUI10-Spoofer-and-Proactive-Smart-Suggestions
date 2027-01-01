package uk.localresearch.oneuimodule2;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceGroupAdapter;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/** Use the current adapter so collapsed and unavailable groups cannot become dead links. */
final class SectionPicker {
    private SectionPicker() {}

    static List<Preference> sections(@Nullable BaseSeslPrefsFragment page) {
        ArrayList<Preference> headings = new ArrayList<>();
        if (page == null || page.getView() == null) return headings;
        RecyclerView.Adapter<?> source = page.getListView().getAdapter();
        if (!(source instanceof PreferenceGroupAdapter)) return headings;
        PreferenceGroupAdapter rows = (PreferenceGroupAdapter) source;
        for (int i = 0; i < rows.getItemCount(); i++) {
            Preference row = rows.getItem(i);
            if (row instanceof PreferenceCategory && row.isVisible() && row.getTitle() != null
                    && row.getTitle().toString().trim().length() > 0
                    && i + 1 < rows.getItemCount() && !(rows.getItem(i + 1) instanceof PreferenceCategory)) {
                headings.add(row);
            }
        }
        return headings;
    }

    static boolean available(@Nullable BaseSeslPrefsFragment page) {
        return sections(page).size() > 1;
    }

    static void show(SettingsActivity activity, @Nullable BaseSeslPrefsFragment page) {
        List<Preference> groups = sections(page);
        if (page == null || groups.size() < 2) return;
        CharSequence[] labels = new CharSequence[groups.size()];
        for (int i = 0; i < groups.size(); i++) labels[i] = groups.get(i).getTitle();
        AlertDialog picker = new AlertDialog.Builder(activity)
                .setTitle(R.string.ui_sections)
                .setItems(labels, (dialog, index) -> {
                    if (!page.isResumed() || page.isHidden() || page.getView() == null) return;
                    RecyclerView list = page.getListView();
                    if (!(list.getAdapter() instanceof PreferenceGroupAdapter)
                            || !(list.getLayoutManager() instanceof LinearLayoutManager)) return;
                    PreferenceGroupAdapter rows = (PreferenceGroupAdapter) list.getAdapter();
                    int position = rows.getPreferenceAdapterPosition(groups.get(index));
                    if (position == RecyclerView.NO_POSITION) return;
                    list.stopScroll();
                    activity.collapseForSearch();
                    ((LinearLayoutManager) list.getLayoutManager()).scrollToPositionWithOffset(position, 0);
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
        SeslGlassHelper.styleDialog(picker);
    }
}
