package uk.localresearch.oneuimodule2;

import android.view.View;
import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

/** Preserve the familiar one-tap jump. Details and pinning never toggle a real feature. */
final class SearchHitPreference extends Preference {
    private final AppsFragment owner;
    private final FeatureSearch item;

    SearchHitPreference(AppsFragment owner, FeatureSearch item) {
        super(owner.requireContext());
        this.owner=owner;
        this.item=item;
        setWidgetLayoutResource(R.layout.search_check);
    }

    @Override public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        View info=holder.findViewById(R.id.setup_info);
        if (info!=null) {
            info.setContentDescription("Check setup for "+item.title);
            info.setOnClickListener(v -> { if (owner.isResumed()) ReviewTools.openItem(owner,item); });
        }
        holder.itemView.setOnLongClickListener(v -> {
            if (!owner.isResumed()) return false;
            FeatureWorkspace.togglePin(owner,item);
            return true;
        });
    }
}
