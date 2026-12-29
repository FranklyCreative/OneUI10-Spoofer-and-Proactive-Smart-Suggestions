package uk.localresearch.oneuimodule2;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import javax.net.ssl.HttpsURLConnection;

/**
 * GitHub Releases checker for the manual action and opt-in daily alerts.
 * Full follows stable releases. Preview only reads tagged preview APKs.
 * Supports both legacy and renamed repository URLs and manually follows bounded
 * HTTPS redirects (HTTP 301/302/303/307/308) strictly across GitHub hosts.
 */
final class UpdateChecker {
    private static final int TIMEOUT_MS = 8000;
    private static final int MAX_RESPONSE_BYTES = 512 * 1024;
    private static final int MAX_NOTES_CHARS = 600;
    static final int MAX_REDIRECTS = 5;

    private UpdateChecker() {}

    static final class ReleaseInfo {
        final String tagName;
        final String name;
        final String htmlUrl;
        final String apkDownloadUrl;
        final String testApkDownloadUrl;
        String notes;
        final String digest;
        final long bytes;

        ReleaseInfo(String tagName, String name, String htmlUrl,
                    String apkDownloadUrl, String testApkDownloadUrl, String notes) {
            this(tagName, name, htmlUrl, apkDownloadUrl, testApkDownloadUrl, notes, null);
        }

        ReleaseInfo(String tagName, String name, String htmlUrl, String apkDownloadUrl,
                    String testApkDownloadUrl, String notes, JSONArray assets) {
            JSONObject selected = null;
            for (int i=0; assets!=null && apkDownloadUrl!=null && i<assets.length(); i++) {
                JSONObject asset=assets.optJSONObject(i);
                if (asset!=null && apkDownloadUrl.equals(asset.optString("browser_download_url"))) {
                    selected=asset;
                    break;
                }
            }
            digest=selected==null ? "" : selected.optString("digest", "");
            bytes=selected==null ? 0L : selected.optLong("size", 0L);
            this.tagName = tagName;
            this.name = name;
            this.htmlUrl = htmlUrl;
            this.apkDownloadUrl = apkDownloadUrl;
            this.testApkDownloadUrl = testApkDownloadUrl;
            this.notes = notes;
        }
    }

    static final class CheckResult {
        final ReleaseInfo info;
        final String error;

        CheckResult(ReleaseInfo info, String error) {
            this.info = info;
            this.error = error;
        }
    }

    /**
     * Compares dotted numeric version strings (e.g. "v2.16" vs "2.9", "2.15.1" vs "2.15").
     * Strips leading 'v'/'V' and any suffix starting with '-'.
     * Returns >0 if a > b, <0 if a < b, 0 if equal or unparseable.
     */
    static int compareVersions(String a, String b) {
        int[] pa = parseVersionParts(a);
        int[] pb = parseVersionParts(b);
        if (pa == null || pb == null) return 0;
        int len = Math.max(pa.length, pb.length);
        for (int i = 0; i < len; i++) {
            int va = i < pa.length ? pa[i] : 0;
            int vb = i < pb.length ? pb[i] : 0;
            if (va != vb) return Integer.compare(va, vb);
        }
        return 0;
    }

    static boolean isNewer(String currentVersion, String latestTag) {
        return compareVersions(latestTag, currentVersion) > 0;
    }

    /**
     * Accepts release HTML and asset URLs from BOTH the legacy repo path
     * (OneUI10-Spoofer-and-Proactive-Smart-Suggestions) and the renamed repo path (Features-Unlocker).
     */
    static boolean isAllowedReleaseUrl(String url) {
        if (url == null) return false;
        String u = url.trim();
        return u.startsWith(Config.ALLOWED_RELEASE_PREFIX)
                || u.startsWith(Config.ALLOWED_RELEASE_PREFIX_RENAMED);
    }

    /** True for standard HTTP redirect statuses including 307 and 308 (Permanent Redirect). */
    static boolean isRedirectStatus(int statusCode) {
        return statusCode == 301
                || statusCode == 302
                || statusCode == 303
                || statusCode == 307
                || statusCode == 308;
    }

    /** Strict HTTPS GitHub host allowlist for redirect targets. */
    static boolean isAllowedGitHubHost(URL url) {
        if (url == null) return false;
        if (!"https".equalsIgnoreCase(url.getProtocol())) return false;
        if (url.getUserInfo() != null) return false;
        String host = url.getHost();
        if (host == null) return false;
        String h = host.trim().toLowerCase(Locale.ROOT);
        return "api.github.com".equals(h)
                || "github.com".equals(h)
                || h.endsWith(".githubusercontent.com");
    }

    /**
     * Resolves a redirect Location header relative to currentUrl and verifies it remains
     * an HTTPS URL on an allowlisted GitHub host. Returns null if rejected.
     */
    static URL resolveAllowedRedirect(URL currentUrl, String location) {
        if (currentUrl == null || location == null) return null;
        String loc = location.trim();
        if (loc.isEmpty()) return null;
        try {
            URL next = new URL(currentUrl, loc);
            return isAllowedGitHubHost(next) ? next : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static int[] parseVersionParts(String raw) {
        if (raw == null) return null;
        String s = raw.trim();
        if (s.isEmpty()) return null;
        if (s.charAt(0) == 'v' || s.charAt(0) == 'V') {
            s = s.substring(1).trim();
        }
        int dash = s.indexOf('-');
        if (dash >= 0) {
            s = s.substring(0, dash).trim();
        }
        if (s.isEmpty()) return null;
        String[] segs = s.split("\\.");
        if (segs.length == 0) return null;
        int[] out = new int[segs.length];
        for (int i = 0; i < segs.length; i++) {
            String seg = segs[i].trim();
            if (seg.isEmpty()) return null;
            try {
                int v = Integer.parseInt(seg);
                if (v < 0) return null;
                out[i] = v;
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return out;
    }

    /** Parses a GitHub Releases API JSON response. Returns null if invalid, draft, or prerelease. */
    static ReleaseInfo parseReleaseJson(String json) {
        if (json == null || json.trim().isEmpty()) return null;
        try {
            JSONObject obj = new JSONObject(json);
            if (obj.optBoolean("draft", false) || obj.optBoolean("prerelease", false)) {
                return null;
            }
            String tag = obj.optString("tag_name", "").trim();
            if (tag.isEmpty()) return null;
            String name = obj.optString("name", tag).trim();
            if (name.isEmpty()) name = tag;

            String htmlUrl = obj.optString("html_url", "").trim();
            if (!isAllowedReleaseUrl(htmlUrl)) {
                htmlUrl = Config.URL_LATEST_RELEASE;
            }

            String apkUrl = null;
            String testApkUrl = null;
            JSONArray assets = obj.optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject a = assets.optJSONObject(i);
                    if (a == null) continue;
                    String aname = a.optString("name", "").trim();
                    String dl = a.optString("browser_download_url", "").trim();
                    if (!isAllowedReleaseUrl(dl)) continue;
                    if (aname.equals("OneUi-Pro-" + tag + ".apk") && dl.endsWith("/download/" + tag + "/" + aname)) {
                        apkUrl = dl;
                    } else if (apkUrl == null && (aname.startsWith("oneuimodule2-") || aname.startsWith("FeaturesUnlocker-")) && aname.endsWith(".apk")) {
                        apkUrl = dl;
                    } else if (testApkUrl == null && aname.startsWith("One-UI-version-check") && aname.endsWith(".apk")) {
                        testApkUrl = dl;
                    }
                }
            }

            String body = obj.optString("body", "").trim();
            if (body.length() > MAX_NOTES_CHARS) {
                body = body.substring(0, MAX_NOTES_CHARS).trim() + "...";
            }
            return new ReleaseInfo(tag, name, htmlUrl, apkUrl, testApkUrl, body, assets);
        } catch (Throwable t) {
            return null;
        }
    }

    /** Only versioned Preview prereleases with the matching asset under that tag are eligible. */
    static ReleaseInfo parsePreviewFeed(String json) {
        if (json == null) return null;
        ReleaseInfo latest = null;
        try {
            JSONArray releases = new JSONArray(json);
            for (int i = 0; i < releases.length(); i++) {
                JSONObject item = releases.optJSONObject(i);
                if (item == null || item.optBoolean("draft", true) || !item.optBoolean("prerelease", false)) continue;
                String tag = item.optString("tag_name", "");
                if (!tag.matches("v[0-9]+[.][0-9]+[.][0-9]+-preview")) continue;
                if (latest != null && !isNewer(latest.tagName, tag)) continue;
                String file = "Features-Unlocker-" + tag.substring(1, tag.length() - "-preview".length()) + "-Preview.apk";
                String page = item.optString("html_url", "");
                String prefix = Config.ALLOWED_RELEASE_PREFIX + "tag/" + tag;
                String repo = page.equals(prefix) ? Config.ALLOWED_RELEASE_PREFIX : Config.ALLOWED_RELEASE_PREFIX_RENAMED;
                if (!page.equals(repo + "tag/" + tag)) continue;
                String base = repo + "download/" + tag + "/";
                JSONArray assets = item.optJSONArray("assets");
                if (assets == null) continue;
                for (int j = 0; j < assets.length(); j++) {
                    JSONObject asset = assets.optJSONObject(j);
                    if (asset == null) continue;
                    String actual = asset.optString("name");
                    if (!file.equals(actual) && !("OneUi-Pro-" + tag + ".apk").equals(actual)) continue;
                    String expected = base + actual;
                    if (!expected.equals(asset.optString("browser_download_url"))) continue;
                    String notes = item.optString("body", "").trim();
                    if (notes.length() > MAX_NOTES_CHARS) notes = notes.substring(0, MAX_NOTES_CHARS) + "…";
                    latest = new ReleaseInfo(tag, item.optString("name", tag), page, expected, null, notes, assets);
                    break;
                }
            }
        } catch (Exception ignored) { return null; }
        return latest;
    }

    static boolean shouldNotify(String installed, ReleaseInfo release, String lastTag) {
        return shouldNotify(installed, release, lastTag, Config.IS_PREVIEW);
    }

    static boolean shouldNotify(String installed, ReleaseInfo release, String lastTag, boolean preview) {
        return release != null && release.apkDownloadUrl != null &&
                release.tagName.matches(preview ? "v[0-9]+[.][0-9]+[.][0-9]+-preview" : "[vV]?[0-9]+([.][0-9]+){1,3}") &&
                isNewer(installed, release.tagName) &&
                (lastTag.isEmpty() || isNewer(lastTag,release.tagName));
    }

    static CheckResult fetchLatestRelease() { return fetch(false); }
    static CheckResult fetchChanges() {
        CheckResult result=fetch(true);
        return result.info!=null?result:fetchLatestRelease();
    }

    // Keep the latest release's own asset digest, never a checksum from another build.
    static ReleaseInfo changesSince(String json,String installed,boolean preview) {
        try {
            JSONArray array=new JSONArray(json);
            java.util.List<ReleaseInfo> releases=new java.util.ArrayList<>();
            for(int i=0;i<array.length();i++) {
                JSONObject row=array.optJSONObject(i);
                if(row==null) continue;
                ReleaseInfo entry=preview ? parsePreviewFeed(new JSONArray().put(row).toString())
                        : parseReleaseJson(row.toString());
                if(entry!=null && entry.apkDownloadUrl!=null) releases.add(entry);
            }
            if(releases.isEmpty())return null;
            releases.sort((a,b)->compareVersions(b.tagName,a.tagName));
            ReleaseInfo latest=releases.get(0);
            StringBuilder notes=new StringBuilder();
            for(ReleaseInfo entry:releases) {
                if(!isNewer(installed,entry.tagName))continue;
                if(notes.length()>3600) { notes.append("More changes on the release page."); break; }
                notes.append(entry.tagName).append("\n").append(entry.notes.isEmpty()?"No notes supplied.":entry.notes).append("\n\n");
            }
            if(notes.length()>0)latest.notes=notes.toString().trim();
            return latest;
        }catch(Exception e){return null;}
    }

    private static CheckResult fetch(boolean history) {
        try {
            URL current = new URL(history || Config.IS_PREVIEW ? Config.URL_PREVIEW_RELEASES_API : Config.URL_LATEST_RELEASE_API);
            if (!isAllowedGitHubHost(current)) {
                return new CheckResult(null, "Update endpoint is not an allowed GitHub host");
            }
            for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
                HttpsURLConnection conn = null;
                try {
                    conn = (HttpsURLConnection) current.openConnection();
                    conn.setRequestMethod("GET");
                    conn.setConnectTimeout(TIMEOUT_MS);
                    conn.setReadTimeout(TIMEOUT_MS);
                    conn.setInstanceFollowRedirects(false);
                    conn.setRequestProperty("Accept", "application/vnd.github+json");
                    conn.setRequestProperty("User-Agent", "FeaturesUnlocker");

                    int code = conn.getResponseCode();
                    if (isRedirectStatus(code)) {
                        String location = conn.getHeaderField("Location");
                        URL next = resolveAllowedRedirect(current, location);
                        if (next == null) {
                            return new CheckResult(null, "Rejected redirect target from GitHub (HTTP " + code + ")");
                        }
                        if (hop == MAX_REDIRECTS) {
                            return new CheckResult(null, "Too many redirects from GitHub (max " + MAX_REDIRECTS + ")");
                        }
                        current = next;
                        continue;
                    }
                    if (code != 200) {
                        return new CheckResult(null, "GitHub returned HTTP " + code);
                    }
                    String json = readBoundedUtf8(conn.getInputStream(), MAX_RESPONSE_BYTES);
                    ReleaseInfo info = history ? changesSince(json,BuildConfig.VERSION_NAME,Config.IS_PREVIEW)
                            : Config.IS_PREVIEW ? parsePreviewFeed(json) : parseReleaseJson(json);
                    if (info == null) {
                        return new CheckResult(null, Config.IS_PREVIEW ? "No matching Preview APK in recent GitHub releases"
                                : "Could not parse GitHub release metadata");
                    }
                    return new CheckResult(info, null);
                } finally {
                    if (conn != null) {
                        try { conn.disconnect(); } catch (Throwable ignored) {}
                    }
                }
            }
            return new CheckResult(null, "Too many redirects from GitHub");
        } catch (Throwable t) {
            String msg = t.getMessage();
            return new CheckResult(null, "Update check failed: " + (msg != null && !msg.isEmpty() ? msg : t.getClass().getSimpleName()));
        }
    }

    private static String readBoundedUtf8(InputStream in, int maxBytes) throws Exception {
        try (InputStream s = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int total = 0;
            int n;
            while ((n = s.read(buf)) != -1) {
                int remain = maxBytes - total;
                if (remain <= 0) break;
                int take = Math.min(n, remain);
                out.write(buf, 0, take);
                total += take;
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
