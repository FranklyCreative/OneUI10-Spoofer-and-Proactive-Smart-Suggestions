package uk.localresearch.oneuimodule2;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Loads the real extracted Samsung Music 16.2.47.3 AGSL from {@code agsl_now_bar_roundrect.json} /
 * {@code agsl_now_bar_squircle.json}. Pass 1 is the travelling comet glow. Pass 2 is a 9x9 blur
 * whose AGSL divides by radius and is never compiled when radius is 0; callers apply hardware
 * {@code RenderEffect} blur tuned from Pass 2's 0.015 uniform radius instead.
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

    /** Returns Samsung's exported Pass 1 uniform defaults array, or null when absent. */
    static JSONArray pass1Uniforms(String json) {
        JSONObject shader = enabledShader(json, 1);
        return shader == null ? null : shader.optJSONArray("uniforms");
    }

    static boolean pass2IsBlur(String json) {
        JSONObject shader = shaderById(json, 2);
        return shader != null && shader.optBoolean("isBlur", false);
    }

    /** Reads Pass 2's crisp 9x9 blur uniform radiusX (0.015 in Music 16.2.47.3 JSONs). */
    static float pass2UniformRadiusX(String json) {
        return shaderUniformFloat(shaderById(json, 2), "radiusX", 0f);
    }

    /** Reads Pass 2's crisp 9x9 blur uniform radiusY (0.015 in Music 16.2.47.3 JSONs). */
    static float pass2UniformRadiusY(String json) {
        return shaderUniformFloat(shaderById(json, 2), "radiusY", 0f);
    }

    /** Reads Pass 2's raw outer radiusX field (0.09 in JSON; avoid multiplying raw by 500). */
    static float pass2OuterRadiusX(String json) {
        JSONObject shader = shaderById(json, 2);
        return shader == null ? 0f : (float) shader.optDouble("radiusX", 0d);
    }

    /** Reads Pass 2's raw outer radiusY field (0.09 in JSON; avoid multiplying raw by 500). */
    static float pass2OuterRadiusY(String json) {
        JSONObject shader = shaderById(json, 2);
        return shader == null ? 0f : (float) shader.optDouble("radiusY", 0d);
    }

    /**
     * Preferred crisp Pass 2 radiusX: uses Pass 2's uniform value (0.015) when present and
     * positive, falling back to the outer radiusX only if no uniform radius is declared.
     */
    static float pass2RadiusX(String json) {
        float uniform = pass2UniformRadiusX(json);
        return uniform > 0f ? uniform : pass2OuterRadiusX(json);
    }

    /**
     * Preferred crisp Pass 2 radiusY: uses Pass 2's uniform value (0.015) when present and
     * positive, falling back to the outer radiusY only if no uniform radius is declared.
     */
    static float pass2RadiusY(String json) {
        float uniform = pass2UniformRadiusY(json);
        return uniform > 0f ? uniform : pass2OuterRadiusY(json);
    }

    /**
     * Guarded Pass 2 AGSL accessor: returns empty string whenever radiusX or radiusY is <= 0
     * or non-finite so Pass 2's {@code offset / normalizedBlurRadius} can never compile/run with 0.
     */
    static String pass2AgslSafe(String json, float radiusX, float radiusY) {
        if (!NowBarGlowMath.canCompilePass2Agsl(radiusX, radiusY)) return "";
        JSONObject shader = enabledShader(json, 2);
        if (shader == null) return "";
        return shader.optString("agslShaderCode", "");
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

    private static float shaderUniformFloat(JSONObject shader, String uniformName, float fallback) {
        if (shader == null || uniformName == null) return fallback;
        JSONArray uniforms = shader.optJSONArray("uniforms");
        if (uniforms == null) return fallback;
        for (int i = 0; i < uniforms.length(); i++) {
            JSONObject u = uniforms.optJSONObject(i);
            if (u != null && uniformName.equals(u.optString("name", ""))) {
                double val = u.optDouble("value", Double.NaN);
                if (!Double.isNaN(val) && !Double.isInfinite(val)) {
                    return (float) val;
                }
            }
        }
        return fallback;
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
