package uk.localresearch.oneuimodule2;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

/** Never request root or write a preference before the user accepts the specific operation. */
final class SystemChangeReview {
    enum Action {
        LIVE(R.string.system_change_live, R.string.system_change_continue),
        INSTALL(R.string.system_change_boot, R.string.system_change_install),
        EXPORT(R.string.system_change_export, R.string.system_change_save);

        final int message, button;
        Action(int message, int button) {
            this.message = message;
            this.button = button;
        }
    }

    private SystemChangeReview() {}

    static void show(Fragment owner, Action action, Runnable apply) {
        if (!owner.isResumed() || owner.isHidden()) return;
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(owner.requireContext())
                .setTitle(action == Action.EXPORT ? R.string.system_change_export_title : R.string.system_change_title)
                .setMessage(owner.getString(action.message) + "\n\n" + owner.getString(R.string.system_change_wallet))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(action.button, (d, w) -> {
                    if (owner.isResumed() && !owner.isHidden() && owner.getView() != null) apply.run();
                }));
    }
}
