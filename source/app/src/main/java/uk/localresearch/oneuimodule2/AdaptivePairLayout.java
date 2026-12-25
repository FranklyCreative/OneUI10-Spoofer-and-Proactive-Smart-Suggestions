package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Two actions, or a flexible field and trailing control. Measure against the actual pane
 * on every pass, including while the drawer is moving. Children stay attached and focused.
 */
public final class AdaptivePairLayout extends LinearLayout {
    public AdaptivePairLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
        setBaselineAligned(false);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        if (getChildCount() == 2 && MeasureSpec.getMode(widthSpec) != MeasureSpec.UNSPECIFIED) {
            View first = getChildAt(0);
            View second = getChildAt(1);
            boolean buttons = first instanceof Button || first instanceof AiGlowButtonFrame;
            boolean both = first.getVisibility() != GONE && second.getVisibility() != GONE;
            float density = getResources().getDisplayMetrics().density;
            int gap = Math.round(8 * density);
            int width = MeasureSpec.getSize(widthSpec) - getPaddingLeft() - getPaddingRight();
            int leading = 0, trailing = 0;
            if (both) {
                second.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED);
                trailing = second.getMeasuredWidth();
                if (buttons) {
                    first.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED);
                    leading = first.getMeasuredWidth();
                } else {
                    // A query must not move the filter while typing. The pending label can wrap.
                    float font = Math.max(1f, getResources().getConfiguration().fontScale);
                    leading = Math.round((first instanceof TextView ? 136 : 310) * density * font);
                }
            }
            boolean inline = both && WindowPolicy.inlineControls(width, leading, trailing, gap);
            setOrientation(inline ? HORIZONTAL : VERTICAL);
            LayoutParams left = (LayoutParams) first.getLayoutParams();
            left.width = inline ? (buttons ? leading : 0) : LayoutParams.MATCH_PARENT;
            left.weight = inline ? 1 : 0;
            LayoutParams right = (LayoutParams) second.getLayoutParams();
            right.width = buttons ? (inline ? trailing : LayoutParams.MATCH_PARENT) : LayoutParams.WRAP_CONTENT;
            right.weight = buttons && inline ? 1 : 0;
            right.topMargin = both && !inline && first instanceof TextView ? gap : 0;
            right.setMarginStart(inline ? gap : 0);
            right.resolveLayoutDirection(getLayoutDirection());
        }
        super.onMeasure(widthSpec, heightSpec);
    }
}
