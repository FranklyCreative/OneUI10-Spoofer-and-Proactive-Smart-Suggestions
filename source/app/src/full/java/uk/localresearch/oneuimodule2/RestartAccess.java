package uk.localresearch.oneuimodule2;

import android.app.Dialog;
import android.content.ComponentName;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.IBinder;
import android.os.RemoteException;
import android.view.View;
import android.widget.Button;

import java.util.Collections;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import rikka.shizuku.Shizuku;

/** Full edition. Only explicit user actions can request Shizuku permission. */
final class RestartAccess {
    static final String MANAGER = "moe.shizuku.privileged.api";
    private static final AtomicInteger REQUEST = new AtomicInteger(6400);
    private RestartAccess() {}

    enum State {
        STOPPED("Start Shizuku, then try again."),
        OLD("Update Shizuku to version 13 or later."),
        ASK("Grant access in Permanent unlocks or when reviewing app restarts."),
        DENIED("Allow OneUi Pro under Authorized applications in Shizuku."),
        READY("Ready for selected One UI settings and app stops. Persistent properties and System UI restarts require root.");

        final String message;
        State(String message) { this.message = message; }
    }

    static State state() {
        try {
            if (!Shizuku.pingBinder()) return State.STOPPED;
            if (Shizuku.isPreV11() || Shizuku.getVersion() < 13) return State.OLD;
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) return State.READY;
            return Shizuku.shouldShowRequestPermissionRationale() ? State.DENIED : State.ASK;
        } catch (RuntimeException offline) {
            return State.STOPPED;
        }
    }

    static boolean offerChoice(SettingsHost host) {
        return host.pkgVersion(MANAGER) != null || state() != State.STOPPED;
    }

    private static final java.util.concurrent.atomic.AtomicBoolean starting = new java.util.concurrent.atomic.AtomicBoolean();

    static void start(SettingsHost host, android.content.Context ctx) {
        if (!starting.compareAndSet(false,true)) {
            host.showToast(ctx.getString(R.string.ui_already_starting_shizuku));
            return;
        }
        android.content.Context app = ctx.getApplicationContext();
        host.showToast(ctx.getString(R.string.ui_starting_shizuku_with_root));
        new Thread(() -> {
            try {
                if (state() == State.STOPPED && RestartHelper.startShizuku(app)) {
                    for (int i=0; i<30 && state()==State.STOPPED; i++) android.os.SystemClock.sleep(200);
                }
            } finally {
                starting.set(false);
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                    if (!(host instanceof SettingsActivity)) return;
                    SettingsActivity activity = (SettingsActivity) host;
                    if (activity.isFinishing() || activity.isDestroyed() || !activity.hasWindowFocus()) return;
                    State current = state();
                    if (current == State.STOPPED) {
                        SeslGlassHelper.showGlassDialog(new androidx.appcompat.app.AlertDialog.Builder(activity)
                                .setTitle(ctx.getString(R.string.ui_shizuku_didn_t_connect))
                                .setMessage(ctx.getString(R.string.ui_check_that_root_is_active_or_start))
                                .setNegativeButton(ctx.getString(R.string.ui_common_coffee_close),null)
                                .setPositiveButton(ctx.getString(R.string.ui_open_shizuku),(d,w) -> openManager(host,activity)));
                    } else {
                        host.showToast(current == State.READY ? ctx.getString(R.string.ui_shizuku_is_running_review_pending_apps) : current.message);
                        activity.recreate();
                    }
                });
            }
        },"shizuku-start").start();
    }

    private static void openManager(SettingsHost host, android.content.Context ctx) {
        try {
            android.content.Intent launch = host.safeLaunchIntent(MANAGER);
            if (launch != null) {
                ctx.startActivity(launch.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
                host.showToast(ctx.getString(R.string.ui_tap_start_in_shizuku_then_return_and));
                return;
            }
        } catch (RuntimeException unavailable) { }
        host.showToast(ctx.getString(R.string.ui_open_shizuku_from_your_apps_and_tap));
    }

    static void configure(SettingsHost host, Dialog sheet, Button apps, Button root,
                          boolean mixed, Runnable confirmed) {
        root.setText(mixed ? sheet.getContext().getString(R.string.ui_apply_all_with_root) : sheet.getContext().getString(R.string.ui_stop_apps_with_root));
        boolean setup = state() == State.STOPPED;
        apps.setText(setup ? sheet.getContext().getString(R.string.ui_start_shizuku_with_root) : mixed ? sheet.getContext().getString(R.string.ui_stop_apps_only_with_shizuku) : sheet.getContext().getString(R.string.ui_stop_apps_with_shizuku));
        apps.setVisibility(View.VISIBLE);
        int request = REQUEST.incrementAndGet();
        Shizuku.OnRequestPermissionResultListener listener = (code, result) -> {
            if (code != request || !sheet.isShowing() || !apps.isAttachedToWindow()) return;
            apps.setEnabled(true);
            root.setEnabled(true);
            if (result == PackageManager.PERMISSION_GRANTED) confirmed.run();
            else host.showToast(State.DENIED.message);
        };
        Shizuku.OnBinderDeadListener disconnected = () -> {
            if (!apps.isEnabled() && sheet.isShowing()) {
                sheet.dismiss();
                host.showToast(State.STOPPED.message);
            }
        };
        // Also unregister when Android tears down the window during activity recreation.
        apps.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {
                Shizuku.addRequestPermissionResultListener(listener);
                Shizuku.addBinderDeadListener(disconnected);
            }
            @Override public void onViewDetachedFromWindow(View view) {
                Shizuku.removeRequestPermissionResultListener(listener);
                Shizuku.removeBinderDeadListener(disconnected);
            }
        });
        apps.setOnClickListener(v -> {
            State current = state();
            if (current == State.STOPPED) {
                sheet.dismiss();
                start(host, apps.getContext());
            } else if (setup) {
                sheet.dismiss();
                host.showToast(sheet.getContext().getString(R.string.ui_shizuku_is_running_review_pending_apps_again));
            } else if (current == State.READY) {
                confirmed.run();
            } else if (current == State.ASK) {
                apps.setEnabled(false);
                root.setEnabled(false);
                try {
                    Shizuku.requestPermission(request);
                } catch (RuntimeException offline) {
                    apps.setEnabled(true);
                    root.setEnabled(true);
                    host.showToast(State.STOPPED.message);
                }
            } else {
                host.showToast(current.message);
            }
        });
    }

    private static RestartHelper.ExecResult unavailable(String message) {
        return new RestartHelper.ExecResult(false, 0, false, message,
                Collections.emptyList(), Collections.emptyList(), false, false);
    }

    /** Runs on the existing exclusive worker. Never falls back to su. */
    static RestartHelper.ExecResult stopApps(RestartHelper.RestartPlan plan) {
        State current = state();
        if (current != State.READY) return unavailable(current.message);
        return withService(service -> RestartHelper.stopAppsOnly(plan, pkg -> {
            if (state() != State.READY) return false;
            try { return service.stopApp(pkg); }
            catch (RemoteException | RuntimeException disconnected) { return false; }
        }), unavailable("Could not connect to Shizuku. Check the service and try again."));
    }

    // Serialize connections so a status refresh cannot unbind another operation's service.
    static synchronized <T> T withService(java.util.function.Function<IAppStopService, T> work, T failure) {
        if (state() != State.READY) return failure;
        Shizuku.UserServiceArgs args = new Shizuku.UserServiceArgs(
                new ComponentName(Config.PKG, AppStopService.class.getName()))
                .version(BuildConfig.VERSION_CODE).daemon(false).processNameSuffix("app_controls");
        Connection connection = new Connection();
        try {
            Shizuku.bindUserService(args, connection);
            if (!connection.connected.await(10, TimeUnit.SECONDS)) return failure;
            IAppStopService service = connection.service;
            return service == null ? failure : work.apply(service);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return failure;
        } catch (RuntimeException e) {
            return failure;
        } finally {
            try { Shizuku.unbindUserService(args, connection, true); }
            catch (RuntimeException disconnected) { /* non-daemon service */ }
        }
    }

    private static final class Connection implements ServiceConnection {
        final CountDownLatch connected = new CountDownLatch(1);
        volatile IAppStopService service;

        @Override public void onServiceConnected(ComponentName name, IBinder binder) {
            service = IAppStopService.Stub.asInterface(binder);
            connected.countDown();
        }

        @Override public void onServiceDisconnected(ComponentName name) {
            service = null;
            connected.countDown();
        }

    }
}
