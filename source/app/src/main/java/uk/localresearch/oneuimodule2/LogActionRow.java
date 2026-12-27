package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.widget.LinearLayout;

/** Keep all the SESL filter and mode buttons accessible as labels or pane widths change. */
public final class LogActionRow extends LinearLayout {
    public LogActionRow(Context context, AttributeSet attrs) {
        super(context, attrs);
        setBaselineAligned(false);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int gap = Math.round(8 * getResources().getDisplayMetrics().density);
        int needed = getPaddingLeft() + getPaddingRight();
        int visible = 0;
        for (int i=0; i<getChildCount(); i++) {
            View button = getChildAt(i);
            if (button.getVisibility() == GONE) continue;
            button.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED);
            needed += button.getMeasuredWidth() + (visible++ == 0 ? 0 : gap);
        }
        boolean stack = MeasureSpec.getMode(widthSpec) != MeasureSpec.UNSPECIFIED
                && needed > MeasureSpec.getSize(widthSpec);
        setOrientation(stack ? VERTICAL : HORIZONTAL);
        visible = 0;
        for (int i=0; i<getChildCount(); i++) {
            View button = getChildAt(i);
            if (button.getVisibility() == GONE) continue;
            LayoutParams lp = (LayoutParams)button.getLayoutParams();
            lp.width = stack ? LayoutParams.MATCH_PARENT : button.getMeasuredWidth();
            lp.weight = stack ? 0 : 1;
            lp.topMargin = stack && visible > 0 ? gap : 0;
            lp.setMarginStart(!stack && visible > 0 ? gap : 0);
            lp.resolveLayoutDirection(getLayoutDirection());
            visible++;
        }
        super.onMeasure(widthSpec, heightSpec);
    }
}
