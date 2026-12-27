package uk.localresearch.oneuimodule2;

import android.app.Activity;
import android.widget.FrameLayout;
import androidx.fragment.app.Fragment;

/** Play and unconfigured releases keep the original support flow and no ads SDK. */
public final class SupportBanner {
    public static void attach(Fragment owner, FrameLayout slot) {}
    public static void refreshSupport(Activity host) {}
    public static boolean options(Activity host) { return false; }
    public static boolean enabled() { return false; }
}
