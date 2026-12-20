package uk.localresearch.oneuimodule2;

import androidx.preference.Preference;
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
        add(page, thanks, host, R.drawable.ic_credit_fahad, "Fahad Ali Javed",
                "GitHub · @fahadalijaved", "https://github.com/fahadalijaved");
        add(page, thanks, host, R.drawable.ic_credit_josh, "Josh Skinner",
                "GitHub · @thatjoshguy67", "https://github.com/thatjoshguy67");
        add(page, thanks, host, R.drawable.ic_credit_eddie, "Eddie",
                "Galaxy Labs · GitHub", "https://github.com/erikhoevik");
        add(page, thanks, host, R.drawable.ic_credit_labs, "Galaxy Labs",
                BuildConfig.IS_PLAY_FLAVOR ? "Project on GitHub" : "Latest release on GitHub",
                BuildConfig.IS_PLAY_FLAVOR ? LABS_PROJECT : LABS_RELEASE);
        add(page, thanks, host, R.drawable.ic_credit_mikey, "DaManMikey",
                "The Cipher Project · Telegram", CIPHER);
        add(page, thanks, host, R.drawable.ic_credit_cipher, "Project Cipher",
                "Community on Telegram", CIPHER);

        PreferenceCategory profiles = page.addCategory(screen, "On X");
        page.addNavigationPref(profiles, 0, "@fahadalijaved", "Fahad Ali Javed", null,
                () -> host.openUrl("https://x.com/fahadalijaved"));
        page.addNavigationPref(profiles, 0, "@thatjoshguy", "Josh Skinner", null,
                () -> host.openUrl("https://x.com/thatjoshguy"));
        page.addNavigationPref(profiles, 0, "@DaRealManMikey", "DaManMikey · Project Cipher", null,
                () -> host.openUrl("https://x.com/DaRealManMikey"));
    }

    private static void add(BaseSeslPrefsFragment page, PreferenceCategory section, SettingsHost host,
                            int icon, String name, String summary, String url) {
        Preference link = page.addNavigationPref(section, 0, name, summary, null, () -> host.openUrl(url));
        link.setIconSpaceReserved(true);
        link.setIcon(icon);
    }
}
