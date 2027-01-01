package uk.localresearch.oneuimodule2;

import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

/** Shared by Tools, About and both product flavours. No profile artwork is fetched. */
final class ContributorLinks {
    private static final String CIPHER = "https://web.telegram.org/a/#-1003155530643";

    static final String LABS_PROJECT = "https://github.com/erikhoevik/Galaxy-Labs-Releases";
    static final String LABS_RELEASE = LABS_PROJECT + "/releases/latest";

    private ContributorLinks() {}

    static void addTo(BaseSeslPrefsFragment page, PreferenceScreen screen, SettingsHost host) {
        PreferenceCategory thanks = page.addCategory(screen, "Special thanks");
        add(thanks, host, R.drawable.ic_credit_fahad, "Fahad Ali Javed",
                "https://github.com/fahadalijaved", "https://x.com/fahadalijaved");
        add(thanks, host, R.drawable.ic_credit_josh, "Josh Skinner",
                "https://github.com/thatjoshguy67", "https://x.com/thatjoshguy");
        add(thanks, host, R.drawable.ic_credit_eddie, "Eddie", "https://github.com/erikhoevik", null);
        if (!BuildConfig.IS_PLAY_FLAVOR) {
            add(thanks, host, R.drawable.ic_oui_security_outline, "jonrazta89 (1Root & OneSU)",
                    "https://github.com/jonrazta89", null);
        }
        add(thanks, host, R.drawable.ic_credit_labs, "Galaxy Labs",
                BuildConfig.IS_PLAY_FLAVOR ? LABS_PROJECT : LABS_RELEASE, null);
        add(thanks, host, R.drawable.ic_credit_mikey, "DaManMikey", CIPHER, "https://x.com/DaRealManMikey");
        add(thanks, host, R.drawable.ic_credit_cipher, "Project Cipher", CIPHER, null);
    }

    private static void add(PreferenceCategory section, SettingsHost host, int icon, String name,
                            String primary, String x) {
        CreditPreference row = new CreditPreference(section.getContext(), null);
        row.setTitle(name);
        row.setIcon(icon);
        row.configure(CIPHER.equals(primary), () -> host.openUrl(primary),
                x == null ? null : () -> host.openUrl(x));
        section.addPreference(row);
    }
}
