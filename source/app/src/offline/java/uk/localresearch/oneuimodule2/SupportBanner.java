package uk.localresearch.oneuimodule2;

import android.app.Activity;
import android.view.View;
import androidx.fragment.app.Fragment;

/** Play contains no promotional link, coffee checkout or ads SDK. */
public final class SupportBanner {
    public static void attach(Fragment owner, View root) {}
    public static void refreshSupport(Activity host) {}
    public static boolean options(Activity host) { return false; }
    public static boolean enabled() { return false; }
    public static boolean adFree(Activity host) { return false; }
}
