package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Persistent pending-restart tracker backed by app-private SharedPreferences.
 * Survives activity recreation and process death, merges diffed configuration changes with
 * any previously failed restart targets, and NEVER clears failed targets simply because
 * root permission was granted.
 */
final class PendingRestartStore {

    private static final String PREF_NAME = "pending_restart_state_v1";
    private static final String K_BASELINE_JSON = "baseline_json";
    private static final String K_FAILED_PKGS = "failed_pkgs_json";
    private static final String K_FAILED_SYSUI = "failed_sysui";

    private PendingRestartStore() {}

    /** Pure-Java immutable state container for unit testing and persistence. */
    static final class State {
        final RestartHelper.PrefsSnapshot baseline;
        final List<String> failedPackages;
        final boolean failedSystemUi;

        State(RestartHelper.PrefsSnapshot baseline, List<String> failedPackages, boolean failedSystemUi) {
            this.baseline = baseline;
            this.failedPackages = failedPackages == null
                    ? Collections.emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(new LinkedHashSet<>(failedPackages)));
            this.failedSystemUi = failedSystemUi;
        }
    }

    /** Computes the effective pending restart plan combining config diffs and retained failed targets. */
    static RestartHelper.RestartPlan computePending(State state, RestartHelper.PrefsSnapshot current) {
        if (current == null) {
            return new RestartHelper.RestartPlan(Collections.emptyList(), false);
        }
        RestartHelper.RestartPlan diff = (state == null || state.baseline == null)
                ? new RestartHelper.RestartPlan(Collections.emptyList(), false)
                : RestartHelper.computePlan(state.baseline, current);
        if (state == null || (state.failedPackages.isEmpty() && !state.failedSystemUi)) {
            return diff;
        }
        Set<String> merged = new LinkedHashSet<>(diff.packagesToForceStop);
        for (String pkg : state.failedPackages) {
            if (RestartHelper.isSafePackageToStop(pkg)) {
                merged.add(pkg);
            }
        }
        return new RestartHelper.RestartPlan(
                new ArrayList<>(merged),
                diff.needsSystemUiRestart || state.failedSystemUi);
    }

    /**
     * Pure-Java state transition after executing a RestartPlan via root.
     * - If root was NOT granted: preserves baseline and failed targets completely unchanged.
     * - If ALL attempted targets succeeded: advances baseline to current (when plan covered all pending)
     *   and removes succeeded targets from failed retry queue.
     * - If SOME targets failed: retains ONLY failed packages and failed System UI for retry, while
     *   advancing baseline so succeeded packages are not needlessly re-queued.
     */
    static State afterExecution(State prior,
                                RestartHelper.PrefsSnapshot current,
                                RestartHelper.RestartPlan attemptedPlan,
                                RestartHelper.ExecResult result,
                                boolean coveredFullPendingDiff) {
        if (prior == null) {
            prior = new State(current, Collections.emptyList(), false);
        }
        if (result == null || !result.accessGranted) {
            return prior;
        }

        Set<String> nextFailed = new LinkedHashSet<>(prior.failedPackages);
        if (result.succeededPackages != null) {
            nextFailed.removeAll(result.succeededPackages);
        }
        if (result.failedPackages != null) {
            for (String f : result.failedPackages) {
                if (RestartHelper.isSafePackageToStop(f)) {
                    nextFailed.add(f);
                }
            }
        }

        boolean nextFailedSysUi = prior.failedSystemUi;
        if (attemptedPlan != null && attemptedPlan.needsSystemUiRestart) {
            nextFailedSysUi = !result.systemUiSucceeded;
        } else if (result.systemUiSucceeded) {
            nextFailedSysUi = false;
        }

        // A one-app review may cover just one target from the current settings diff.
        // Retain the remaining targets before advancing the baseline, including System UI.
        if (!coveredFullPendingDiff && attemptedPlan != null && current != null
                && result.succeededPackages != null && (!result.succeededPackages.isEmpty() || result.systemUiSucceeded)) {
            RestartHelper.RestartPlan remaining = computePending(prior, current);
            nextFailed.addAll(remaining.packagesToForceStop);
            nextFailed.removeAll(result.succeededPackages);
            if (remaining.needsSystemUiRestart && !result.systemUiSucceeded) nextFailedSysUi = true;
            return new State(current, new ArrayList<>(nextFailed), nextFailedSysUi);
        }
        RestartHelper.PrefsSnapshot nextBaseline = coveredFullPendingDiff ? current : prior.baseline;
        return new State(nextBaseline, new ArrayList<>(nextFailed), nextFailedSysUi);
    }

    static String serializeSnapshot(RestartHelper.PrefsSnapshot s) {
        if (s == null) return "";
        try {
            JSONObject o = new JSONObject();
            o.put("enabled", s.enabled);
            o.put("oneui", s.oneui);
            o.put("sep", s.sep);
            o.put("features", s.features);
            o.put("getprop", s.getprop);
            o.put("aiVersionOn", s.aiVersionOn);
            o.put("aiVersion", s.aiVersion);
            o.put("sysuiHeadline", s.sysuiHeadline);
            o.put("modelOn", s.modelOn);
            o.put("model", s.model);
            o.put("marketName", s.marketName);
            o.put("device", s.device);
            o.put("product", s.product);
            o.put("anyScoped", s.anyScoped);
            o.put("objectEraser", s.objectEraser);
            o.put("aiAssistSuite", s.aiAssistSuite);
            o.put("healthAssist", s.healthAssist);
            o.put("nowSuite", s.nowSuite);
            o.put("liveEffectGs", s.liveEffectGs);
            o.put("zoomEnhancer", s.zoomEnhancer);
            o.put("smartView", s.smartView);
            o.put("galleryLiveWallpaper", s.galleryLiveWallpaper);
            o.put("edgePanel", s.edgePanel);
            o.put("callRecordingOtherApps", s.callRecordingOtherApps);
            o.put("galleryShortsCountry", s.galleryShortsCountry);
            o.put("cameraOpenGate", s.cameraOpenGate);
            o.put("proScan", s.proScan);
            o.put("gallerySmartLasso", s.gallerySmartLasso);
            o.put("gallerySearchSummary", s.gallerySearchSummary);
            o.put("browserDevMenu", s.browserDevMenu);
            o.put("galleryCreateMovie", s.galleryCreateMovie);
            o.put("weatherPde", s.weatherPde);
            o.put("galleryAiMenu", s.galleryAiMenu);
            o.put("videoTab", s.videoTab);
            JSONObject presets = new JSONObject();
            for (Map.Entry<String, Boolean> e : s.presets.entrySet()) {
                presets.put(e.getKey(), Boolean.TRUE.equals(e.getValue()));
            }
            o.put("presets", presets);
            return o.toString();
        } catch (Throwable ignored) {
            return "";
        }
    }

    static RestartHelper.PrefsSnapshot deserializeSnapshot(String json) {
        if (json == null || json.trim().isEmpty()) return null;
        try {
            JSONObject o = new JSONObject(json);
            Map<String, Boolean> presets = new LinkedHashMap<>();
            JSONObject pObj = o.optJSONObject("presets");
            if (pObj != null) {
                Iterator<String> it = pObj.keys();
                while (it.hasNext()) {
                    String k = it.next();
                    presets.put(k, pObj.optBoolean(k, false));
                }
            }
            return new RestartHelper.PrefsSnapshot(
                    o.optBoolean("enabled", Config.D_ENABLED),
                    o.optInt("oneui", Config.D_ONEUI),
                    o.optInt("sep", Config.D_SEP),
                    o.optBoolean("features", Config.D_FEATURES),
                    o.optBoolean("getprop", Config.D_GETPROP),
                    o.optBoolean("aiVersionOn", Config.D_AI_VERSION_ON),
                    o.optInt("aiVersion", Config.D_AI_VERSION),
                    o.optBoolean("sysuiHeadline", Config.D_SYSUI_HEADLINE),
                    o.optBoolean("modelOn", Config.D_MODEL_ON),
                    o.optString("model", Config.D_MODEL),
                    o.optString("marketName", Config.D_MARKETNAME),
                    o.optString("device", Config.D_DEVICE),
                    o.optString("product", Config.D_PRODUCT),
                    o.optBoolean("anyScoped", Config.D_ANY_SCOPED),
                    presets,
                    o.optBoolean("objectEraser", Config.D_OBJECT_ERASER),
                    o.optBoolean("aiAssistSuite", Config.D_AI_ASSIST_SUITE),
                    o.optBoolean("healthAssist", Config.D_HEALTH_ASSIST),
                    o.optBoolean("nowSuite", Config.D_NOW_SUITE),
                    o.optBoolean("liveEffectGs", Config.D_LIVE_EFFECT_GS),
                    o.optBoolean("zoomEnhancer", Config.D_GALLERY_ZOOM_ENHANCER),
                    o.optBoolean("smartView", Config.D_SMART_VIEW),
                    o.optBoolean("galleryLiveWallpaper", Config.D_GALLERY_LIVE_WALLPAPER),
                    o.optBoolean("edgePanel", Config.D_EDGE_PANEL),
                    o.optBoolean("callRecordingOtherApps", Config.D_CALL_RECORDING_OTHER_APPS),
                    o.optBoolean("galleryShortsCountry", Config.D_GALLERY_SHORTS_COUNTRY),
                    o.optBoolean("cameraOpenGate", Config.D_CAMERA_OPEN_GATE),
                    o.optBoolean("proScan", Config.D_PRO_SCAN),
                    o.optBoolean("gallerySmartLasso", Config.D_GALLERY_SMART_LASSO),
                    o.optBoolean("gallerySearchSummary", Config.D_GALLERY_SEARCH_SUMMARY),
                    o.optBoolean("browserDevMenu", Config.D_BROWSER_DEV_MENU),
                    o.optBoolean("galleryCreateMovie", Config.D_GALLERY_CREATE_MOVIE),
                    o.optBoolean("weatherPde", Config.D_WEATHER_PDE),
                    o.optBoolean("galleryAiMenu", Config.D_GALLERY_AI_MENU),
                    o.optBoolean("videoTab", Config.D_VIDEO_TAB)
            );
        } catch (Throwable ignored) {
            return null;
        }
    }

    static State loadOrInit(Context ctx, RestartHelper.PrefsSnapshot currentSnapshot) {
        if (ctx == null || BuildConfig.IS_PLAY_FLAVOR) {
            return new State(currentSnapshot, Collections.emptyList(), false);
        }
        SharedPreferences sp = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        String rawBase = sp.getString(K_BASELINE_JSON, null);
        RestartHelper.PrefsSnapshot base = deserializeSnapshot(rawBase);
        if (base == null) {
            State initial = new State(currentSnapshot, Collections.emptyList(), false);
            save(ctx, initial);
            return initial;
        }
        List<String> failed = new ArrayList<>();
        String rawFailed = sp.getString(K_FAILED_PKGS, null);
        if (rawFailed != null && !rawFailed.isEmpty()) {
            try {
                JSONArray arr = new JSONArray(rawFailed);
                for (int i = 0; i < arr.length(); i++) {
                    String p = arr.optString(i, "").trim();
                    if (!p.isEmpty()) failed.add(p);
                }
            } catch (Throwable ignored) {}
        }
        boolean failedSysUi = sp.getBoolean(K_FAILED_SYSUI, false);
        return new State(base, failed, failedSysUi);
    }

    static void save(Context ctx, State state) {
        if (ctx == null || state == null || BuildConfig.IS_PLAY_FLAVOR) return;
        SharedPreferences sp = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        JSONArray arr = new JSONArray();
        for (String p : state.failedPackages) {
            arr.put(p);
        }
        sp.edit()
                .putString(K_BASELINE_JSON, serializeSnapshot(state.baseline))
                .putString(K_FAILED_PKGS, arr.toString())
                .putBoolean(K_FAILED_SYSUI, state.failedSystemUi)
                .apply();
    }

    static void markAllApplied(Context ctx, RestartHelper.PrefsSnapshot currentSnapshot) {
        save(ctx, new State(currentSnapshot, Collections.emptyList(), false));
    }
}
