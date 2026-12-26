package uk.localresearch.oneuimodule2;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** Focused JVM checks for v4.8.14 that compile with plain javac. */
public final class ProactiveMilestoneTest {
    static int fails = 0;

    static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS " : "FAIL ") + name);
        if (!ok) fails++;
    }

    static int countToken(String haystack, String token) {
        if (haystack == null || token == null || token.isEmpty()) return 0;
        int n = 0, from = 0;
        while (true) {
            int i = haystack.indexOf(token, from);
            if (i < 0) return n;
            n++;
            from = i + token.length();
        }
    }

    public static void main(String[] args) throws Exception {
        List<ProactiveSuggestionExtractor.Suggestion> route =
                ProactiveSuggestionExtractor.extract("Sam", "Meet at the cafe, directions please");
        List<ProactiveSuggestionExtractor.Suggestion> link =
                ProactiveSuggestionExtractor.extract("Sam", "Read https://example.org/a");
        List<ProactiveSuggestionExtractor.Suggestion> bad =
                ProactiveSuggestionExtractor.extract("Sam", "javascript:alert(1) intent://x file:///tmp/a");
        List<ProactiveSuggestionExtractor.Suggestion> event =
                ProactiveSuggestionExtractor.extract("Sam", "Appointment tomorrow at 09:00");
        check("extractor Plan route",
                route.stream().anyMatch(s -> "Plan route".equals(s.label)));
        check("extractor Review link keeps https",
                link.stream().anyMatch(s -> "Review link".equals(s.label)
                        && "https://example.org/a".equals(s.payload)));
        check("extractor blocks unsafe schemes",
                bad.stream().noneMatch(s -> "Review link".equals(s.label))
                && !ProactiveSuggestionExtractor.isSafeHttpUrl("javascript:alert(1)")
                && !ProactiveSuggestionExtractor.isSafeHttpUrl("intent://x")
                && !ProactiveSuggestionExtractor.isSafeHttpUrl("file:///tmp/a"));
        check("extractor Add event",
                event.stream().anyMatch(s -> "Add event".equals(s.label)));
        check("denylist blocks banking Wallet Pass Settings Store",
                ProactiveSuggestionExtractor.isHardDenied("com.android.settings")
                && ProactiveSuggestionExtractor.isHardDenied("com.sec.android.app.samsungapps")
                && ProactiveSuggestionExtractor.isHardDenied("com.samsung.android.wallet")
                && ProactiveSuggestionExtractor.isHardDenied("com.samsung.android.samsungpass")
                && ProactiveSuggestionExtractor.isHardDenied("com.monzo.android")
                && !ProactiveSuggestionExtractor.isAllowedPackage("com.samsung.android.samsungpass",
                        Collections.singleton("com.samsung.android.samsungpass")));
        check("Config defaults for the three toggles are false",
                sourceContains("app/src/main/java/uk/localresearch/oneuimodule2/Config.java",
                        "D_PROACTIVE_ASSISTANCE = false")
                && sourceContains("app/src/main/java/uk/localresearch/oneuimodule2/Config.java",
                        "D_BIXBY_WEB_AUTOMATION = false")
                && sourceContains("app/src/main/java/uk/localresearch/oneuimodule2/Config.java",
                        "D_PAC_GEMINI_PROVIDER = false")
                && sourceContains("app/src/main/java/uk/localresearch/oneuimodule2/Config.java",
                        "proactive_assistance_enabled")
                && sourceContains("app/src/main/java/uk/localresearch/oneuimodule2/Config.java",
                        "bixby_web_automation_unlock")
                && sourceContains("app/src/main/java/uk/localresearch/oneuimodule2/Config.java",
                        "pac_gemini_provider_unlock")
                && sourceContains("app/src/main/java/uk/localresearch/oneuimodule2/Config.java",
                        "D_BIXBY_BROWSER_BRIDGE = false")
                && sourceContains("app/src/main/java/uk/localresearch/oneuimodule2/Config.java",
                        "D_BIXBY_SBROWSER_CONSENT = false"));
        check("tile label is sentence case and uses the custom icon",
                sourceContains("app/res/values/strings_proactive.xml",
                        "<string name=\"proactive_tile_label\">Proactive assistance</string>")
                && sourceContains("app/src/full/AndroidManifest.xml",
                        "android:icon=\"@drawable/ic_proactive_tile\"")
                && sourceContains("app/src/full/AndroidManifest.xml",
                        "ProactiveAssistanceTileService"));
        check("version is 4.8.22 / 77",
                sourceContains("app/build.gradle.kts", "versionCode = 77")
                && sourceContains("app/build.gradle.kts", "versionName = \"4.8.22\""));
        check("v4.8.18 proactive bridge keeps keys and network out of System UI hooks",
                !sourceContains("app/src/full/java/uk/localresearch/oneuimodule2/SysUiReplyHooks.java", "GeminiAuthStore")
                && !sourceContains("app/src/full/java/uk/localresearch/oneuimodule2/SysUiReplyHooks.java", "GeminiFallbackClient")
                && !sourceContains("app/src/full/java/uk/localresearch/oneuimodule2/SysUiReplyHooks.java", "HttpURLConnection")
                && !sourceContains("app/src/full/java/uk/localresearch/oneuimodule2/ProactiveSysUiChips.java", "GeminiAuthStore")
                && !sourceContains("app/src/full/java/uk/localresearch/oneuimodule2/ProactiveSysUiChips.java", "HttpURLConnection")
                && !sourceContains("app/src/full/java/uk/localresearch/oneuimodule2/ProactivePopupController.java", "GeminiAuthStore")
                && !sourceContains("app/src/full/java/uk/localresearch/oneuimodule2/ProactivePopupController.java", "HttpURLConnection")
                && sourceContains("app/src/full/java/uk/localresearch/oneuimodule2/SysUiReplyHooks.java", "RECEIVER_NOT_EXPORTED")
                && sourceContains("app/src/full/java/uk/localresearch/oneuimodule2/SysUiBridge.java", "pushProactive(")
                && sourceContains("app/src/play/java/uk/localresearch/oneuimodule2/SysUiBridge.java", "pushProactive(")
                && !sourceContains("app/src/play/java/uk/localresearch/oneuimodule2/SysUiBridge.java", "sendBroadcast"));
        check("manifest adds QS tile without uses-permission",
                sourceContains("app/src/full/AndroidManifest.xml", "ProactiveAssistanceTileService")
                && sourceContains("app/src/full/AndroidManifest.xml",
                        "android.permission.BIND_QUICK_SETTINGS_TILE")
                && !sourceContains("app/src/full/AndroidManifest.xml",
                        "<uses-permission android:name=\"android.permission.BIND_QUICK_SETTINGS_TILE\"")
                && sourceContains("app/AndroidManifest.xml", "android:supportsRtl=\"true\""));

        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        Document fa = factory.newDocumentBuilder().parse(Path.of("app/res/values-fa/strings.xml").toFile());
        Document en = factory.newDocumentBuilder().parse(Path.of("app/res/values/strings.xml").toFile());
        check("values-fa/strings.xml is well-formed",
                fa.getDocumentElement() != null && "resources".equals(fa.getDocumentElement().getTagName()));
        NodeList enNodes = en.getElementsByTagName("string");
        NodeList faNodes = fa.getElementsByTagName("string");
        boolean names = enNodes.getLength() == faNodes.getLength();
        for (int i = 0; i < enNodes.getLength(); i++) {
            String name = ((Element) enNodes.item(i)).getAttribute("name");
            boolean found = false;
            for (int j = 0; j < faNodes.getLength(); j++) {
                if (name.equals(((Element) faNodes.item(j)).getAttribute("name"))) found = true;
            }
            names &= found;
        }
        check("values-fa/strings.xml placeholder and name parity", names
                && countToken(Files.readString(Path.of("app/res/values/strings.xml")), "%s")
                    == countToken(Files.readString(Path.of("app/res/values-fa/strings.xml")), "%s")
                && countToken(Files.readString(Path.of("app/res/values/strings.xml")), "%d")
                    == countToken(Files.readString(Path.of("app/res/values-fa/strings.xml")), "%d"));
        check("full values-fa files exist",
                Files.exists(Path.of("app/src/full/res/values-fa/whats_new.xml"))
                && Files.readString(Path.of("app/src/full/res/values-fa/whats_new.xml")).contains("%1$s")
                && Files.readString(Path.of("app/res/values-fa/strings_v42.xml")).contains("%1$s")
                && Files.readString(Path.of("app/res/values-fa/strings_v42.xml")).contains("%2$d")
                && Files.readString(Path.of("app/res/values-fa/strings_v42.xml")).contains("%d"));

        System.out.println(fails == 0 ? "ALL PASS" : fails + " FAILED");
        System.exit(fails);
    }

    static boolean sourceContains(String path, String needle) throws Exception {
        return Files.readString(Path.of(path)).contains(needle);
    }
}
