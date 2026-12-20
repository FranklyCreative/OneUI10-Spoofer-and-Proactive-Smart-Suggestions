package uk.localresearch.oneuimodule2;

import java.util.HashMap;
import java.util.Map;

/** Read-only transformations of Samsung Camera's declared rear recording profiles. */
final class CameraVideoOptions {
    static final String GATE = "BACK_CAMCORDER_RESOLUTION_FEATURE_MAP_1920X1440";
    static final String FHD = "BACK_CAMCORDER_RESOLUTION_FEATURE_MAP_1920X1080_24FPS";
    static final String UHD = "BACK_CAMCORDER_RESOLUTION_FEATURE_MAP_3840X2160_24FPS";
    static final String FHD30 = "BACK_CAMCORDER_RESOLUTION_FEATURE_MAP_1920X1080";
    static final String UHD30 = "BACK_CAMCORDER_RESOLUTION_FEATURE_MAP_3840X2160";
    static final String SIZE = "RESOLUTION_1920X1440";
    static final String ENABLE = "SUPPORT_OPEN_GATE";
    private static final String MODE = "supported-mode";

    private CameraVideoOptions() {}

    static boolean mainProcess(String pkg, String process) {
        return BetaSupport.CAMERA.equals(pkg) && pkg.equals(process);
    }

    private static boolean includes(String modes, String token) {
        for (String s : modes.split(",")) if (token.equals(s.trim())) return true;
        return false;
    }

    static boolean standardPortrait(String key) {
        return FHD30.equals(key) || UHD30.equals(key);
    }

    static boolean relevant(String key, boolean gate, boolean portrait) {
        return (gate && GATE.equals(key)) || (portrait && (FHD.equals(key) || UHD.equals(key) || standardPortrait(key)));
    }

    // Returning the original object means no change. Never mutate shared maps or fabricate a missing profile.
    static Map<?, ?> profile(String key, Map<?, ?> original, boolean gate, boolean portrait) {
        if (original == null || !relevant(key, gate, portrait)) return original;
        Object raw = original.get(MODE);
        if (!(raw instanceof String)) return original;
        String modes = (String) raw;
        if (GATE.equals(key)) {
            if (!"false".equals(original.get("value")) || !includes(modes, "video")) return original;
            Map<Object, Object> result = new HashMap<>(original);
            result.put("value", "true");
            // Keep the declared Pro video route so its indicator can select the 4:3 stream.
            // Open Gate runs at normal speed, never in Super Steady.
            result.put("super-vdis", "false");
            return result;
        }
        // Samsung only shows frame rates when both the 30 and 24 fps rows are in the portrait list.
        if (standardPortrait(key) && !includes(modes, "video")) return original;
        if (!"true".equals(original.get("value")) || !includes(modes, "pro_video")
                || includes(modes, "portrait_video")) return original;
        Map<Object, Object> result = new HashMap<>(original);
        result.put(MODE, modes + ",portrait_video");
        return result;
    }
}
