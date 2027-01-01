package uk.localresearch.oneuimodule2;

import java.util.Map;

/** Classifies the few saved flags visible to an ordinary app. Never a live call verdict. */
final class SamsungStatus {
    private SamsungStatus() {}

    enum Listing { UNKNOWN, INCLUDED, EXCLUDED }
    enum Access { MISSING_APP, MISSING_CORE, MISSING_SERVICE, NO_GRANT, GRANTED, UNKNOWN }
    enum Selection { UNKNOWN, SELECTED, UNSELECTED, DISABLED }

    static Listing whatsApp(String packages) {
        if (packages == null || packages.trim().isEmpty()) return Listing.UNKNOWN;
        for (String name : packages.split(";")) {
            if ("com.whatsapp".equals(name.trim())) return Listing.INCLUDED;
        }
        return Listing.EXCLUDED;
    }

    static Access credentials(boolean app, boolean core, boolean service, boolean grant) {
        if (!app) return Access.MISSING_APP;
        if (!core) return Access.MISSING_CORE;
        if (!service) return Access.MISSING_SERVICE;
        return grant ? Access.GRANTED : Access.NO_GRANT;
    }

    static Selection selection(Map<String, ?> prefs, String key) {
        if (prefs == null || key == null || prefs.isEmpty()) return Selection.UNKNOWN;
        if (Boolean.FALSE.equals(prefs.get("enabled"))) return Selection.DISABLED;
        Object value = prefs.get(key);
        if (!(value instanceof Boolean)) return Selection.UNKNOWN;
        return Boolean.TRUE.equals(value) ? Selection.SELECTED : Selection.UNSELECTED;
    }
}
