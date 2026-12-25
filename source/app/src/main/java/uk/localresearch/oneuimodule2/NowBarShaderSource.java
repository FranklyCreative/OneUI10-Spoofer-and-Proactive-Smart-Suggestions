package uk.localresearch.oneuimodule2;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Loads the real extracted Samsung Now Bar AGSL from {@code agsl_now_bar_roundrect.json} /
 * {@code agsl_now_bar_squircle.json}. Pass 1 is the travelling glow. Pass 2 is a blur whose
 * AGSL divides by radius and is never compiled here; callers apply {@code RenderEffect} instead.
 */
final class NowBarShaderSource {
    private NowBarShaderSource() {}

    static final String ASSET_ROUNDRECT = "agsl_now_bar_roundrect.json";
    static final String ASSET_SQUIRCLE = "agsl_now_bar_squircle.json";

    static String assetName(boolean squircle) {
        return squircle ? ASSET_SQUIRCLE : ASSET_ROUNDRECT;
    }

    static String pass1Agsl(String json) {
        JSONObject shader = enabledShader(json, 1);
        if (shader == null) return "";
        return shader.optString("agslShaderCode", "");
    }

    static String pass1CanvasAgsl(String json) {
        return NowBarGlowMath.stripComposableUniform(pass1Agsl(json));
    }

    static boolean pass2IsBlur(String json) {
        JSONObject shader = shaderById(json, 2);
        return shader != null && shader.optBoolean("isBlur", false);
    }

    static float pass2RadiusX(String json) {
        JSONObject shader = shaderById(json, 2);
        return shader == null ? 0f : (float) shader.optDouble("radiusX", 0d);
    }

    static float pass2RadiusY(String json) {
        JSONObject shader = shaderById(json, 2);
        return shader == null ? 0f : (float) shader.optDouble("radiusY", 0d);
    }

    static int frameRate(String json) {
        try {
            JSONObject root = new JSONObject(json);
            int fps = root.optInt("frameRate", NowBarGlowMath.TARGET_FPS);
            return fps > 0 ? fps : NowBarGlowMath.TARGET_FPS;
        } catch (Throwable ignored) {
            return NowBarGlowMath.TARGET_FPS;
        }
    }

    static boolean looksLikeRoundRect(String agsl) {
        return agsl != null && agsl.contains("getRoundedRectPoint") && agsl.contains("uCornerRadius");
    }

    static boolean looksLikeSquircle(String agsl) {
        return agsl != null && agsl.contains("getSquirclePoint") && agsl.contains("uSquirclePower");
    }

    private static JSONObject enabledShader(String json, int id) {
        JSONObject shader = shaderById(json, id);
        if (shader == null || !shader.optBoolean("enabled", false)) return null;
        return shader;
    }

    private static JSONObject shaderById(String json, int id) {
        if (json == null || json.isEmpty()) return null;
        try {
            JSONArray shaders = new JSONObject(json).optJSONArray("shaders");
            if (shaders == null) return null;
            for (int i = 0; i < shaders.length(); i++) {
                JSONObject s = shaders.optJSONObject(i);
                if (s != null && s.optInt("id", -1) == id) return s;
            }
        } catch (Throwable ignored) {}
        return null;
    }
}
