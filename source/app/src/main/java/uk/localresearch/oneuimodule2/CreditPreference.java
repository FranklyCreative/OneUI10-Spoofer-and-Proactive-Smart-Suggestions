package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.widget.ImageButton;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;


/** A non-clickable name with independently focusable profile actions. */
public final class CreditPreference extends Preference {
    private Runnable primary, twitter;
    private boolean telegram;

    public CreditPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setLayoutResource(R.layout.credit_row);
        setSelectable(false);
        setPersistent(false);
    }

    public void configure(boolean telegram, Runnable primary, Runnable twitter) {
        this.telegram = telegram;
        this.primary = primary;
        this.twitter = twitter;
        notifyChanged();
    }

    @Override public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        bind(holder, R.id.credit_primary, telegram ? R.drawable.credit_telegram : R.drawable.credit_github,
                telegram ? "Telegram" : "GitHub", primary);
        bind(holder, R.id.credit_x, R.drawable.credit_x, "X", twitter);
    }

    private void bind(PreferenceViewHolder holder, int id, int icon, String platform, Runnable action) {
        ImageButton button = (ImageButton) holder.findViewById(id);
        button.setVisibility(action == null ? View.GONE : View.VISIBLE);
        button.setImageResource(icon);
        button.setContentDescription(getTitle() + " · " + platform);
        if (android.os.Build.VERSION.SDK_INT >= 26) button.setTooltipText(platform);
        button.setOnClickListener(action == null ? null : v -> action.run());
    }
}
