package uk.localresearch.oneuimodule2;

import android.graphics.*;
import android.text.Layout;
import android.text.Spannable;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.TextView;
import java.util.Calendar;

/** The printed word stays accessible and keeps the exact advances of its original typeface.
 * Only the two capitals in the app title use illustrated glyphs. */
public final class HolidayTitle extends View implements ViewTreeObserver.OnPreDrawListener {
    private final ViewGroup header;
    private final TextView title;
    private final String word;
    private final int second;
    private final Bitmap sheet;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Rect ink = new Rect();
    private final RectF box = new RectF();
    private final int[] base = new int[2], position = new int[2];
    private final ForegroundColorSpan firstInk = new ForegroundColorSpan(Color.TRANSPARENT);
    private final ForegroundColorSpan secondInk = new ForegroundColorSpan(Color.TRANSPARENT);
    private final Runnable retire = this::removeDecoration;
    private int dx, dy, opacity;
    private float size;
    private boolean drawing;

    static boolean visible(int year, int month, int day) {
        return year == 2026 && month == Calendar.DECEMBER && day >= 1 && day <= 26;
    }

    /** Responsive expanded collapsing title size (sp): prominent 44 sp bold hero for OneUi Pro Home. */
    static float expandedTitleSp(boolean isHeroHome, int screenWidthDp, boolean landscape) {
        if (isHeroHome) {
            return (landscape || screenWidthDp < 360) ? 36f : 44f;
        }
        return landscape ? 26f : 32f;
    }

    private static boolean today() {
        Calendar c = Calendar.getInstance();
        return visible(c.get(Calendar.YEAR),c.get(Calendar.MONTH),c.get(Calendar.DAY_OF_MONTH));
    }

    public static void attach(ViewGroup header, String word, int second) {
        if (!today() || second <= 0 || second >= word.length()) return;
        header.post(() -> {
            TextView title = findTitle(header, word);
            if (title == null || !header.isAttachedToWindow()) return;
            HolidayTitle art = new HolidayTitle(header,title,word,second);
            if (art.sheet == null) return;
            header.getOverlay().add(art);
            art.layout(0,0,header.getWidth(),header.getHeight());
            header.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> art.layout(0,0,r-l,b-t));
        });
    }

    private static TextView findTitle(ViewGroup parent,String word) {
        for (int i=0;i<parent.getChildCount();i++) {
            View v=parent.getChildAt(i);
            if (v instanceof TextView && word.contentEquals(((TextView)v).getText())) return (TextView)v;
            if (v instanceof ViewGroup && !(v instanceof androidx.appcompat.widget.Toolbar)) {
                TextView match=findTitle((ViewGroup)v,word);
                if (match!=null) return match;
            }
        }
        return null;
    }

    private HolidayTitle(ViewGroup host,TextView text,String name,int index) {
        super(host.getContext());
        header=host;
        title=text;
        word=name;
        second=index;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        BitmapFactory.Options options=new BitmapFactory.Options();
        options.inSampleSize=2;
        options.inMutable=true;
        sheet=BitmapFactory.decodeResource(getResources(),R.drawable.christmas_title_letters,options);
        if (sheet != null && Color.luminance(title.getCurrentTextColor())>.45f) tintInk();
    }

    // Adapt only dark, neutral ink below the hats to the night theme. Keep alpha and fabric shading.
    private void tintInk() {
        int w=sheet.getWidth(), h=sheet.getHeight();
        int[] line=new int[w];
        for (int y=h*35/100;y<h;y++) {
            sheet.getPixels(line,0,w,0,y,w,1);
            for (int x=0;x<w;x++) {
                int p=line[x], max=Math.max(Color.red(p),Math.max(Color.green(p),Color.blue(p)));
                if (max<96 && Color.alpha(p)!=0) {
                    int tone=249-max;
                    line[x]=Color.argb(Color.alpha(p),tone,tone,tone);
                }
            }
            sheet.setPixels(line,0,w,0,y,w,1);
        }
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!today()) return;
        header.getViewTreeObserver().addOnPreDrawListener(this);
        Calendar end=Calendar.getInstance();
        end.clear();
        end.set(2026, Calendar.DECEMBER, 27);
        postDelayed(retire,Math.max(1L,end.getTimeInMillis()-System.currentTimeMillis()));
    }

    private void removeDecoration() {
        removeCallbacks(retire);
        ViewTreeObserver observer=header.getViewTreeObserver();
        if (observer.isAlive()) observer.removeOnPreDrawListener(this);
        inkVisible(true);
        drawing=false;
        invalidate();
    }

    @Override protected void onDetachedFromWindow() {
        removeDecoration();
        super.onDetachedFromWindow();
    }

    private void inkVisible(boolean visible) {
        if (!(title.getText() instanceof Spannable)) {
            if (visible) return;
            title.setText(title.getText(),TextView.BufferType.SPANNABLE);
        }
        if (!(title.getText() instanceof Spannable)) return;
        Spannable s=(Spannable)title.getText();
        if (visible) {
            s.removeSpan(firstInk);
            s.removeSpan(secondInk);
        } else if (s.getSpanStart(firstInk)!=0 || s.getSpanStart(secondInk)!=second) {
            s.setSpan(firstInk,0,1,Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            s.setSpan(secondInk,second,second+1,Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    @Override public boolean onPreDraw() {
        Layout layout=title.getLayout();
        boolean show=title.isShown() && layout!=null && layout.getLineCount()==1
                && layout.getEllipsisCount(0)==0 && word.contentEquals(title.getText())
                && word.contentEquals(layout.getText()) && getHeight()>0;
        float a=1;
        for (View v=title;v!=header && v!=null;v=v.getParent() instanceof View ? (View)v.getParent() : null)
            a*=v.getAlpha();
        int alpha=Math.round(a*255);
        title.getLocationInWindow(position);
        header.getLocationInWindow(base);
        int x=position[0]-base[0], y=position[1]-base[1];
        boolean changed=dx!=x || dy!=y || opacity!=alpha || size!=title.getTextSize();
        dx=x; dy=y; opacity=alpha; size=title.getTextSize();
        if (show) show=place(null,layout,0,false) && place(null,layout,second,true);
        inkVisible(!show);
        if (changed || drawing!=show) { drawing=show; invalidate(); }
        return true;
    }

    @Override protected void onDraw(Canvas canvas) {
        Layout layout=title.getLayout();
        if (!drawing || opacity==0 || layout==null || !word.contentEquals(layout.getText())) return;
        paint.setAlpha(opacity);
        place(canvas,layout,0,false);
        place(canvas,layout,second,true);
    }

    // The ink bounds of each 1774 × 887 sprite define its baseline and bearing.
    private final Rect leftCell=new Rect(), rightCell=new Rect();
    private boolean place(Canvas canvas, Layout layout,int at,boolean right) {
        title.getPaint().getTextBounds(word,at,at+1,ink);
        float x=dx+title.getCompoundPaddingLeft()-title.getScrollX()+layout.getPrimaryHorizontal(at)+ink.left;
        float bottom=dy+title.getBaseline()+ink.bottom-title.getScrollY();
        float left=right ? 1145f : 223f;
        float sx=ink.width()/(right ? 362f : 474f);
        float sy=ink.height()/(right ? 498f : 506f);
        if (sy<=0 || sx<=0 || bottom<ink.height()) return false;
        float vertical=Math.min(sy,(bottom-1)/(right ? 730f : 738f));
        if (vertical<.90f*sy) return false;
        Rect source=right ? rightCell : leftCell;
        source.set(right ? sheet.getWidth()/2 : 0,0,right ? sheet.getWidth() : sheet.getWidth()/2,sheet.getHeight());
        float origin=x+(right ? 887-left : -left)*sx;
        float top=bottom-(right ? 798 : 805)*vertical;
        box.set(origin,top,origin+887*sx,top+887*vertical);
        if (canvas!=null) canvas.drawBitmap(sheet,source,box,paint);
        return true;
    }
}
