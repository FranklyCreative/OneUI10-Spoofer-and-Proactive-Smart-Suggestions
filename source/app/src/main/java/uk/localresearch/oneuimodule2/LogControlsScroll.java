package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.util.AttributeSet;
import androidx.core.widget.NestedScrollView;

/** Keep a viewport for the log output in landscape, split windows and with the IME. */
public final class LogControlsScroll extends NestedScrollView {
    public LogControlsScroll(Context context, AttributeSet attrs) { super(context, attrs); }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        if (MeasureSpec.getMode(heightSpec) == MeasureSpec.AT_MOST) {
            int limit = Math.round(MeasureSpec.getSize(heightSpec) * 0.55f);
            heightSpec = MeasureSpec.makeMeasureSpec(limit, MeasureSpec.AT_MOST);
        }
        super.onMeasure(widthSpec, heightSpec);
    }
}
