package uk.localresearch.oneuimodule2;
import android.app.Application;
import android.content.Context;
import android.content.res.Configuration;
import android.view.*;
import android.widget.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.GraphicsMode;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@org.robolectric.annotation.Config(sdk=35, application=Application.class,qualifiers="en-rGB-w384dp-h832dp-xhdpi")
public final class ApplyReviewTest {
  @Test public void pairedLabelsFitAfterWindowChanges() {
    Application app=RuntimeEnvironment.getApplication();
    for(boolean dark:new boolean[]{true,false}) for(boolean rtl:new boolean[]{true,false}) {
      Configuration cfg=new Configuration(app.getResources().getConfiguration());
      cfg.uiMode=dark?Configuration.UI_MODE_NIGHT_YES:Configuration.UI_MODE_NIGHT_NO;
      cfg.fontScale=rtl?1.45f:1.0f;
      Context ctx=new ContextThemeWrapper(app.createConfigurationContext(cfg),R.style.Theme_FeaturesUnlocker);
      View root=LayoutInflater.from(ctx).inflate(R.layout.sheet_pending_restarts,null);
      TextView primary=root.findViewById(R.id.sheet_btn_apply);
      TextView later=root.findViewById(R.id.sheet_btn_later);
      TextView done=root.findViewById(R.id.sheet_btn_mark_done);
      AdaptivePairLayout pair=(AdaptivePairLayout)done.getParent();
      root.setLayoutDirection(rtl?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);
      pair.setLayoutDirection(rtl?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);
      if(rtl){later.setText("لاحقًا");done.setText("تحديد جميع التغييرات كمكتملة");}
      float density=ctx.getResources().getDisplayMetrics().density;
      for(int dp:new int[]{320,384,744,560,280,844,320}){
        for(int visibility:new int[]{View.VISIBLE,View.GONE,View.VISIBLE}){
          done.setVisibility(visibility);
          root.measure(View.MeasureSpec.makeMeasureSpec((int)(dp*density),View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec((int)(360*density),View.MeasureSpec.EXACTLY));
          root.layout(0,0,root.getMeasuredWidth(),root.getMeasuredHeight());
          for(TextView v:new TextView[]{primary,later,done}){
            if(v.getVisibility()==View.GONE) continue;
            assertTrue("touch height "+dp,v.getHeight()>=Math.round(48*density));
            assertTrue("bounds "+dp,v.getLeft()>=0&&v.getRight()<=((View)v.getParent()).getWidth());
            for (int line=0;line<v.getLineCount();line++) assertEquals(0,v.getLayout().getEllipsisCount(line));
          }
          if(visibility==View.GONE) assertEquals(primary.getWidth(),later.getWidth());
          else {
            assertTrue(Math.abs(later.getWidth()-done.getWidth())<=1);
            if(pair.getOrientation()==LinearLayout.VERTICAL) assertTrue(done.getTop()>later.getBottom());
            else assertTrue(rtl?done.getRight()<later.getLeft():later.getRight()<done.getLeft());
          }
        }
      }
    }
  }
  @Test public void bottomRemainsReachableWithLongList() {
    Application app=RuntimeEnvironment.getApplication();
    for(float fs:new float[]{1.0f,1.45f,2f}) for(boolean rtl:new boolean[]{true,false}) {
      Configuration cfg=new Configuration(app.getResources().getConfiguration());
      cfg.fontScale=fs;
      Context ctx=new ContextThemeWrapper(app.createConfigurationContext(cfg),R.style.Theme_FeaturesUnlocker);
      androidx.core.widget.NestedScrollView root=(androidx.core.widget.NestedScrollView) LayoutInflater.from(ctx).inflate(R.layout.sheet_pending_restarts,null);
      root.setLayoutDirection(rtl?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);
      root.findViewById(R.id.sheet_apps_section).setVisibility(View.VISIBLE);
      root.findViewById(R.id.sheet_sysui_section).setVisibility(View.VISIBLE);
      ((TextView)root.findViewById(R.id.sheet_apps_list)).setText("• Samsung sample app\n".repeat(45));
      TextView apps=root.findViewById(R.id.sheet_btn_apps_only);
      TextView apply=root.findViewById(R.id.sheet_btn_apply);
      TextView later=root.findViewById(R.id.sheet_btn_later);
      TextView done=root.findViewById(R.id.sheet_btn_mark_done);
      apps.setVisibility(View.VISIBLE);
      for (int[] wh:new int[][]{{280,320},{384,740},{744,550},{844,290},{320,490}})
       for (boolean hasDone:new boolean[]{false,true}) {
        done.setVisibility(hasDone?View.VISIBLE:View.GONE);
        float d=ctx.getResources().getDisplayMetrics().density;
        int w=Math.round(wh[0]*d),h=Math.round(wh[1]*d);
        root.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
        root.layout(0,0,w,h);
        root.scrollTo(0,100000);
        assertTrue(root.getScrollY()>0);
        assertFalse(root.canScrollVertically(1));
        for(TextView button:new TextView[]{apps,apply,later,done}) {
          if (button.getVisibility()!=View.VISIBLE) continue;
          android.graphics.Rect rect=new android.graphics.Rect();
          button.getDrawingRect(rect);
          root.offsetDescendantRectToMyCoords(button,rect);
          assertTrue("button must clear the bottom",rect.bottom-root.getScrollY()<=h-Math.round(d*20));
          assertTrue("button never leaves horizontal pane",rect.left>=0 && rect.right<=w);
          assertTrue("button fully reachable",rect.height()<=h && rect.height()>=Math.round(48*d));
          for(int i=0;i<button.getLineCount();i++) assertEquals(0,button.getLayout().getEllipsisCount(i));
        }
        root.scrollTo(0,0);
      }
    }
  }
}
