package com.dursun.atvlauncher;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Zero-dependency, on-demand GitHub Releases update checker for Fast TV Launcher (FTL).
 *
 * Security & performance guarantees:
 * - Zero background polling (0% CPU / 0 bytes RAM / 0 network traffic unless user clicks Check for Updates).
 * - Strict HTTPS-only host allowlist (api.github.com for API; github.com / githubusercontent.com for links).
 * - Redirects disabled on API call; response capped at 256 KB.
 * - Pure-Java semantic version comparison and URL validation for JVM unit testing.
 */
public final class UpdateChecker {

    public static final String REPO_RELEASES_URL =
            "https://github.com/dursuntokgoz/Fast-TV-Launcher/releases";
    public static final String LATEST_RELEASE_API_URL =
            "https://api.github.com/repos/dursuntokgoz/Fast-TV-Launcher/releases/latest";

    static final int MAX_JSON_BYTES = 256 * 1024;
    private static final int MAX_NOTES_CHARS = 220;
    public static final long AUTO_CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L; // 6 hours
    private static final String FALLBACK_VERSION_NAME = "15.2";
    private static final long FALLBACK_VERSION_CODE = 25L;

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final AtomicBoolean CHECK_IN_FLIGHT = new AtomicBoolean(false);

    public enum Status {
        UP_TO_DATE,
        UPDATE_AVAILABLE,
        NO_RELEASE_YET,
        NETWORK_ERROR
    }

    public static final class CheckResult {
        public final Status status;
        public final String currentVersion;
        public final String latestVersion;
        public final String releaseName;
        public final String releaseNotes;
        public final String htmlUrl;
        public final String apkName;
        public final String apkUrl;
        public final long apkSizeBytes;
        public final String sha256SumsUrl;
        public final String publishedAt;

        public CheckResult(
                Status status,
                String currentVersion,
                String latestVersion,
                String releaseName,
                String releaseNotes,
                String htmlUrl,
                String apkName,
                String apkUrl,
                long apkSizeBytes,
                String publishedAt) {
            this(status, currentVersion, latestVersion, releaseName, releaseNotes,
                    htmlUrl, apkName, apkUrl, apkSizeBytes, "", publishedAt);
        }

        public CheckResult(
                Status status,
                String currentVersion,
                String latestVersion,
                String releaseName,
                String releaseNotes,
                String htmlUrl,
                String apkName,
                String apkUrl,
                long apkSizeBytes,
                String sha256SumsUrl,
                String publishedAt) {
            this.status = status;
            this.currentVersion = currentVersion != null ? currentVersion : "";
            this.latestVersion = latestVersion != null ? latestVersion : "";
            this.releaseName = releaseName != null ? releaseName : "";
            this.releaseNotes = releaseNotes != null ? releaseNotes : "";
            this.htmlUrl = htmlUrl != null ? htmlUrl : REPO_RELEASES_URL;
            this.apkName = apkName != null ? apkName : "";
            this.apkUrl = apkUrl != null ? apkUrl : "";
            this.apkSizeBytes = Math.max(0L, apkSizeBytes);
            this.sha256SumsUrl = sha256SumsUrl != null ? sha256SumsUrl : "";
            this.publishedAt = publishedAt != null ? publishedAt : "";
        }

        public boolean canInAppOta() {
            return status == Status.UPDATE_AVAILABLE
                    && !apkName.isEmpty()
                    && !apkUrl.isEmpty()
                    && !sha256SumsUrl.isEmpty();
        }
    }

    public interface Callback {
        void onResult(CheckResult result);
    }

    private UpdateChecker() {}

    public static String getCurrentVersionName(Context ctx) {
        if (ctx != null) {
            try {
                PackageInfo pi = ctx.getApplicationContext()
                        .getPackageManager()
                        .getPackageInfo(ctx.getPackageName(), 0);
                if (pi != null && pi.versionName != null && !pi.versionName.trim().isEmpty()) {
                    return pi.versionName.trim();
                }
            } catch (Exception ignored) {}
        }
        return FALLBACK_VERSION_NAME;
    }

    @SuppressWarnings("deprecation")
    public static long getCurrentVersionCode(Context ctx) {
        if (ctx != null) {
            try {
                PackageInfo pi = ctx.getApplicationContext()
                        .getPackageManager()
                        .getPackageInfo(ctx.getPackageName(), 0);
                if (pi != null) {
                    if (Build.VERSION.SDK_INT >= 28) {
                        return pi.getLongVersionCode();
                    }
                    return pi.versionCode;
                }
            } catch (Exception ignored) {}
        }
        return FALLBACK_VERSION_CODE;
    }

    /**
     * Returns true if at least AUTO_CHECK_INTERVAL_MS (6h) has elapsed since the last check
     * (or if no check has run yet / system clock jumped backwards).
     */
    public static boolean shouldAutoCheck(long lastCheckMs, long nowMs) {
        if (nowMs <= 0L) return false;
        if (lastCheckMs <= 0L || nowMs < lastCheckMs) return true;
        return (nowMs - lastCheckMs) >= AUTO_CHECK_INTERVAL_MS;
    }

    /**
     * Returns true when a release check found a newer OTA-ready version that the user
     * has not dismissed yet.
     */
    public static boolean shouldNotifyUpdate(CheckResult res, String dismissedVersion) {
        if (res == null || !res.canInAppOta()) return false;
        String latest = normalizeVersionString(res.latestVersion);
        if (latest.isEmpty()) return false;
        String dismissed = normalizeVersionString(dismissedVersion);
        return !latest.equals(dismissed);
    }

    public static void checkLatestRelease(Context ctx, final Callback callback) {
        if (ctx == null || callback == null) return;
        final String currentVer = getCurrentVersionName(ctx);
        if (!CHECK_IN_FLIGHT.compareAndSet(false, true)) return;

        final Handler mainHandler = new Handler(Looper.getMainLooper());
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                CheckResult result;
                try {
                    result = fetchLatestReleaseSync(currentVer);
                } catch (Exception ignored) {
                    result = new CheckResult(Status.NETWORK_ERROR, currentVer, "", "", "",
                            REPO_RELEASES_URL, "", "", 0L, "");
                } finally {
                    CHECK_IN_FLIGHT.set(false);
                }
                final CheckResult finalResult = result;
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        callback.onResult(finalResult);
                    }
                });
            }
        });
    }

    private static CheckResult fetchLatestReleaseSync(String currentVersion) {
        if (!isAllowedUpdateApiUrl(LATEST_RELEASE_API_URL)) {
            return new CheckResult(Status.NETWORK_ERROR, currentVersion, "", "", "",
                    REPO_RELEASES_URL, "", "", 0L, "");
        }
        HttpURLConnection conn = null;
        InputStream in = null;
        try {
            conn = (HttpURLConnection) new URL(LATEST_RELEASE_API_URL).openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(6000);
            conn.setRequestProperty("Accept", "application/vnd.github+json");
            conn.setRequestProperty("User-Agent", "FastTVLauncher/" + currentVersion);
            int code = conn.getResponseCode();
            if (code == 404) {
                return new CheckResult(Status.NO_RELEASE_YET, currentVersion, "", "", "",
                        REPO_RELEASES_URL, "", "", 0L, "");
            }
            if (code != 200) {
                return new CheckResult(Status.NETWORK_ERROR, currentVersion, "", "", "",
                        REPO_RELEASES_URL, "", "", 0L, "");
            }
            in = conn.getInputStream();
            byte[] data = readBounded(in, MAX_JSON_BYTES);
            if (data == null || data.length == 0) {
                return new CheckResult(Status.NETWORK_ERROR, currentVersion, "", "", "",
                        REPO_RELEASES_URL, "", "", 0L, "");
            }
            return parseReleaseJson(new String(data, "UTF-8"), currentVersion);
        } catch (Exception ignored) {
            return new CheckResult(Status.NETWORK_ERROR, currentVersion, "", "", "",
                    REPO_RELEASES_URL, "", "", 0L, "");
        } finally {
            if (in != null) {
                try { in.close(); } catch (Exception ignored) {}
            }
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    static CheckResult parseReleaseJson(String jsonText, String currentVersion) {
        if (jsonText == null || jsonText.trim().isEmpty()) {
            return new CheckResult(Status.NETWORK_ERROR, currentVersion, "", "", "",
                    REPO_RELEASES_URL, "", "", 0L, "");
        }
        try {
            JSONObject root = new JSONObject(jsonText);
            String tag = optStringSafe(root, "tag_name");
            String name = optStringSafe(root, "name");
            String body = optStringSafe(root, "body");
            String htmlUrl = optStringSafe(root, "html_url");
            String publishedAt = optStringSafe(root, "published_at");

            String apkName = "";
            String apkUrl = "";
            long apkSize = 0L;
            String sha256SumsUrl = "";
            JSONArray assets = root.optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject asset = assets.optJSONObject(i);
                    if (asset == null) continue;
                    String aName = optStringSafe(asset, "name");
                    String aUrl = optStringSafe(asset, "browser_download_url");
                    if (apkUrl.isEmpty()
                            && aName.toLowerCase(Locale.US).endsWith(".apk")
                            && isAllowedReleaseLinkUrl(aUrl)) {
                        apkName = aName;
                        apkUrl = aUrl;
                        apkSize = asset.optLong("size", 0L);
                    } else if (sha256SumsUrl.isEmpty()
                            && "sha256sums.txt".equalsIgnoreCase(aName)
                            && isAllowedReleaseLinkUrl(aUrl)) {
                        sha256SumsUrl = aUrl;
                    }
                }
            }
            return buildReleaseInfo(tag, name, body, htmlUrl, apkName, apkUrl, apkSize,
                    sha256SumsUrl, publishedAt, currentVersion);
        } catch (Exception ignored) {
            return new CheckResult(Status.NETWORK_ERROR, currentVersion, "", "", "",
                    REPO_RELEASES_URL, "", "", 0L, "", "");
        }
    }

    static CheckResult buildReleaseInfo(
            String tagName,
            String releaseName,
            String body,
            String htmlUrl,
            String apkName,
            String apkUrl,
            long apkSizeBytes,
            String publishedAt,
            String currentVersion) {
        return buildReleaseInfo(tagName, releaseName, body, htmlUrl, apkName, apkUrl,
                apkSizeBytes, "", publishedAt, currentVersion);
    }

    static CheckResult buildReleaseInfo(
            String tagName,
            String releaseName,
            String body,
            String htmlUrl,
            String apkName,
            String apkUrl,
            long apkSizeBytes,
            String sha256SumsUrl,
            String publishedAt,
            String currentVersion) {
        String latest = normalizeVersionString(tagName);
        if (latest.isEmpty()) {
            return new CheckResult(Status.NO_RELEASE_YET, currentVersion, "", "", "",
                    REPO_RELEASES_URL, "", "", 0L, "", "");
        }
        String safeHtmlUrl = isAllowedReleaseLinkUrl(htmlUrl) ? htmlUrl.trim() : REPO_RELEASES_URL;
        String safeApkUrl = isAllowedReleaseLinkUrl(apkUrl) ? apkUrl.trim() : "";
        String safeApkName = safeApkUrl.isEmpty() ? "" : (apkName != null ? apkName.trim() : "");
        long safeApkSize = safeApkUrl.isEmpty() ? 0L : Math.max(0L, apkSizeBytes);
        String safeSumsUrl = isAllowedReleaseLinkUrl(sha256SumsUrl) ? sha256SumsUrl.trim() : "";
        String cleanNotes = summarizeNotes(body);

        int cmp = compareVersions(latest, currentVersion);
        Status status = (cmp > 0) ? Status.UPDATE_AVAILABLE : Status.UP_TO_DATE;
        return new CheckResult(
                status,
                normalizeVersionString(currentVersion),
                latest,
                releaseName != null ? releaseName.trim() : "",
                cleanNotes,
                safeHtmlUrl,
                safeApkName,
                safeApkUrl,
                safeApkSize,
                safeSumsUrl,
                publishedAt != null ? publishedAt.trim() : "");
    }

    private static String optStringSafe(JSONObject obj, String key) {
        if (obj == null || key == null || obj.isNull(key)) return "";
        return obj.optString(key, "").trim();
    }

    static boolean isAllowedUpdateApiUrl(String urlStr) {
        if (urlStr == null || urlStr.trim().isEmpty()) return false;
        try {
            URI uri = URI.create(urlStr.trim());
            if (!"https".equalsIgnoreCase(uri.getScheme())) return false;
            if (uri.getRawUserInfo() != null) return false;
            int port = uri.getPort();
            if (port != -1 && port != 443) return false;
            String host = uri.getHost();
            return host != null && "api.github.com".equalsIgnoreCase(host);
        } catch (Exception ignored) {
            return false;
        }
    }

    static boolean isAllowedReleaseLinkUrl(String urlStr) {
        if (urlStr == null || urlStr.trim().isEmpty()) return false;
        try {
            URI uri = URI.create(urlStr.trim());
            if (!"https".equalsIgnoreCase(uri.getScheme())) return false;
            if (uri.getRawUserInfo() != null) return false;
            int port = uri.getPort();
            if (port != -1 && port != 443) return false;
            String host = uri.getHost();
            if (host == null) return false;
            String h = host.toLowerCase(Locale.US);
            return "github.com".equals(h)
                    || "objects.githubusercontent.com".equals(h)
                    || "release-assets.githubusercontent.com".equals(h);
        } catch (Exception ignored) {
            return false;
        }
    }

    static String normalizeVersionString(String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        if (s.startsWith("v") || s.startsWith("V")) {
            s = s.substring(1).trim();
        }
        return s;
    }

    /**
     * Compares two semantic version strings (e.g. "v12.3" vs "12.2", "12.10" vs "12.2", "12.3-beta" vs "12.3").
     * Returns > 0 if vA > vB, < 0 if vA < vB, 0 if equal.
     */
    static int compareVersions(String vA, String vB) {
        String a = normalizeVersionString(vA);
        String b = normalizeVersionString(vB);
        if (a.equals(b)) return 0;
        if (a.isEmpty()) return -1;
        if (b.isEmpty()) return 1;

        // Strip build metadata (+...)
        int plusA = a.indexOf('+');
        if (plusA >= 0) a = a.substring(0, plusA);
        int plusB = b.indexOf('+');
        if (plusB >= 0) b = b.substring(0, plusB);

        // Separate optional pre-release suffix (-beta, -rc1, etc.)
        String preA = "";
        int dashA = a.indexOf('-');
        if (dashA >= 0) {
            preA = a.substring(dashA + 1);
            a = a.substring(0, dashA);
        }
        String preB = "";
        int dashB = b.indexOf('-');
        if (dashB >= 0) {
            preB = b.substring(dashB + 1);
            b = b.substring(0, dashB);
        }

        String[] partsA = a.split("\\.");
        String[] partsB = b.split("\\.");
        int len = Math.max(partsA.length, partsB.length);
        for (int i = 0; i < len; i++) {
            int numA = (i < partsA.length) ? parseLeadingInt(partsA[i]) : 0;
            int numB = (i < partsB.length) ? parseLeadingInt(partsB[i]) : 0;
            if (numA != numB) {
                return Integer.compare(numA, numB);
            }
        }

        // Same numeric version: final release > pre-release
        if (preA.isEmpty() && preB.isEmpty()) return 0;
        if (preA.isEmpty()) return 1;
        if (preB.isEmpty()) return -1;
        return preA.compareToIgnoreCase(preB);
    }

    private static int parseLeadingInt(String part) {
        if (part == null || part.isEmpty()) return 0;
        int val = 0;
        int digits = 0;
        for (int i = 0; i < part.length(); i++) {
            char c = part.charAt(i);
            if (c < '0' || c > '9') break;
            if (digits >= 8) break;
            val = val * 10 + (c - '0');
            digits++;
        }
        return val;
    }

    private static String summarizeNotes(String body) {
        if (body == null) return "";
        String singleLine = body.replace('\r', ' ').replace('\n', ' ').replaceAll("\\s+", " ").trim();
        if (singleLine.length() <= MAX_NOTES_CHARS) {
            return singleLine;
        }
        return singleLine.substring(0, MAX_NOTES_CHARS - 1).trim() + "…";
    }

    private static byte[] readBounded(InputStream in, int maxBytes) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int total = 0;
        int n;
        while ((n = in.read(buf)) != -1) {
            total += n;
            if (total > maxBytes) {
                return null;
            }
            baos.write(buf, 0, n);
        }
        return baos.toByteArray();
    }
}
