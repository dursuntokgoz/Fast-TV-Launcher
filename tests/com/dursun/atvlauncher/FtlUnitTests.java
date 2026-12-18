package com.dursun.atvlauncher;

import java.net.InetAddress;
import java.util.Map;

/**
 * Zero-dependency JVM unit & security regression test suite for Fast TV Launcher (FTL).
 * Executed locally via ./scripts/run_tests.sh and in GitHub Actions CI before emulator/release stages.
 */
public final class FtlUnitTests {

    private static int passed = 0;
    private static int failed = 0;

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
        } else {
            failed++;
            System.err.println("FAIL: " + name);
        }
    }

    public static void main(String[] args) throws Exception {
        testUpdateCheckerVersionComparison();
        testUpdateCheckerUrlAllowlists();
        testUpdateCheckerBuildReleaseInfo();
        testPinHashingAndVerification();
        testCompanionWebServerSecurity();
        testWeatherAndBingUrlAllowlists();
        testOemAppFilterHeuristics();
        testLabelNormalizer();
        testL10nCompleteness();

        System.out.println("FTL JVM Unit Tests: " + passed + " passed, " + failed + " failed.");
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void testUpdateCheckerVersionComparison() {
        check("ver equal simple", UpdateChecker.compareVersions("12.2", "12.2") == 0);
        check("ver equal v-prefix", UpdateChecker.compareVersions("v12.2", "12.2") == 0);
        check("ver equal trailing zero", UpdateChecker.compareVersions("12.2.0", "12.2") == 0);
        check("ver minor greater", UpdateChecker.compareVersions("v12.3", "12.2") > 0);
        check("ver minor double digit", UpdateChecker.compareVersions("12.10", "12.2") > 0);
        check("ver major greater", UpdateChecker.compareVersions("13.0", "12.9.9") > 0);
        check("ver smaller", UpdateChecker.compareVersions("12.1", "12.2") < 0);
        check("ver prerelease < final", UpdateChecker.compareVersions("12.3-beta", "12.3") < 0);
        check("ver final > prerelease", UpdateChecker.compareVersions("12.3", "12.3-rc1") > 0);
        check("ver prerelease > older final", UpdateChecker.compareVersions("12.3-beta", "12.2") > 0);
        check("ver build metadata ignored", UpdateChecker.compareVersions("12.2+build16", "12.2") == 0);
        check("ver empty vs non-empty", UpdateChecker.compareVersions("", "12.2") < 0);
        check("ver null vs null", UpdateChecker.compareVersions(null, null) == 0);
    }

    private static void testUpdateCheckerUrlAllowlists() {
        check("api allowlist valid",
                UpdateChecker.isAllowedUpdateApiUrl(UpdateChecker.LATEST_RELEASE_API_URL));
        check("api reject http",
                !UpdateChecker.isAllowedUpdateApiUrl("http://api.github.com/repos/dursuntokgoz/Fast-TV-Launcher/releases/latest"));
        check("api reject evil domain",
                !UpdateChecker.isAllowedUpdateApiUrl("https://api.github.com.evil.com/releases"));
        check("api reject userinfo",
                !UpdateChecker.isAllowedUpdateApiUrl("https://api.github.com@evil.com/releases"));
        check("api reject non-443 port",
                !UpdateChecker.isAllowedUpdateApiUrl("https://api.github.com:8443/repos/dursuntokgoz/Fast-TV-Launcher/releases/latest"));
        check("api allow explicit 443 port",
                UpdateChecker.isAllowedUpdateApiUrl("https://api.github.com:443/repos/dursuntokgoz/Fast-TV-Launcher/releases/latest"));
        check("api reject null", !UpdateChecker.isAllowedUpdateApiUrl(null));

        check("link allowlist github.com",
                UpdateChecker.isAllowedReleaseLinkUrl("https://github.com/dursuntokgoz/Fast-TV-Launcher/releases/tag/v12.3"));
        check("link allowlist objects.githubusercontent.com",
                UpdateChecker.isAllowedReleaseLinkUrl("https://objects.githubusercontent.com/github-production-release-asset/foo.apk"));
        check("link allowlist release-assets.githubusercontent.com",
                UpdateChecker.isAllowedReleaseLinkUrl("https://release-assets.githubusercontent.com/foo.apk"));
        check("link reject http",
                !UpdateChecker.isAllowedReleaseLinkUrl("http://github.com/dursuntokgoz/Fast-TV-Launcher/releases"));
        check("link reject evil host",
                !UpdateChecker.isAllowedReleaseLinkUrl("https://evil.example.com/Fast-TV-Launcher.apk"));
        check("link reject userinfo spoof",
                !UpdateChecker.isAllowedReleaseLinkUrl("https://github.com@evil.example.com/foo.apk"));
        check("link reject non-443 port",
                !UpdateChecker.isAllowedReleaseLinkUrl("https://github.com:8443/dursuntokgoz/Fast-TV-Launcher/releases"));
    }

    private static void testUpdateCheckerBuildReleaseInfo() {
        UpdateChecker.CheckResult newer = UpdateChecker.buildReleaseInfo(
                "v12.3",
                "Fast TV Launcher v12.3",
                "New release notes\nwith line break",
                "https://github.com/dursuntokgoz/Fast-TV-Launcher/releases/tag/v12.3",
                "Fast-TV-Launcher-v12.3.apk",
                "https://github.com/dursuntokgoz/Fast-TV-Launcher/releases/download/v12.3/Fast-TV-Launcher-v12.3.apk",
                1600000L,
                "2026-12-19T00:00:00Z",
                "12.2");
        check("release info newer status", newer.status == UpdateChecker.Status.UPDATE_AVAILABLE);
        check("release info latest normalized", "12.3".equals(newer.latestVersion));
        check("release info apk preserved", "Fast-TV-Launcher-v12.3.apk".equals(newer.apkName));
        check("release info notes single-line", !newer.releaseNotes.contains("\n"));

        UpdateChecker.CheckResult same = UpdateChecker.buildReleaseInfo(
                "v12.2", "v12.2", "", "https://evil.com/phish",
                "evil.apk", "https://evil.com/evil.apk", 1234L, "", "12.2");
        check("release info up to date", same.status == UpdateChecker.Status.UP_TO_DATE);
        check("release info unsafe html url sanitized", UpdateChecker.REPO_RELEASES_URL.equals(same.htmlUrl));
        check("release info unsafe apk url stripped", same.apkUrl.isEmpty() && same.apkName.isEmpty());

        UpdateChecker.CheckResult emptyTag = UpdateChecker.buildReleaseInfo(
                "", "", "", "", "", "", 0L, "", "12.2");
        check("release info empty tag -> NO_RELEASE_YET", emptyTag.status == UpdateChecker.Status.NO_RELEASE_YET);
    }

    private static void testPinHashingAndVerification() {
        String h1 = UiPreferences.hashPinForStorage("1234");
        String h2 = UiPreferences.hashPinForStorage("1234");
        check("pin hash prefix", h1.startsWith("sha256:"));
        check("pin hash salted uniqueness", !h1.equals(h2));
        check("pin hash does not contain plaintext", !h1.endsWith(":1234"));
        check("pin verify correct", UiPreferences.verifyPinAgainstStored("1234", h1));
        check("pin verify wrong", !UiPreferences.verifyPinAgainstStored("9999", h1));
        check("pin verify short", !UiPreferences.verifyPinAgainstStored("123", h1));
        check("pin verify null", !UiPreferences.verifyPinAgainstStored(null, h1));
        check("pin verify legacy plaintext compat", UiPreferences.verifyPinAgainstStored("1234", "1234"));
        check("pin verify legacy wrong", !UiPreferences.verifyPinAgainstStored("0000", "1234"));
        check("pin verify malformed stored", !UiPreferences.verifyPinAgainstStored("1234", "sha256:broken"));
        check("pin stored valid hash", UiPreferences.isValidStoredPin(h1));
        check("pin stored valid legacy", UiPreferences.isValidStoredPin("1234"));
        check("pin stored reject malformed hash", !UiPreferences.isValidStoredPin("sha256:broken"));
        check("pin stored reject empty", !UiPreferences.isValidStoredPin(""));
        check("pin stored reject null", !UiPreferences.isValidStoredPin(null));
    }

    private static void testCompanionWebServerSecurity() throws Exception {
        // Host header DNS rebinding guard
        check("host localhost", CompanionWebServer.isAllowedHostHeader("localhost:8787"));
        check("host 127.0.0.1", CompanionWebServer.isAllowedHostHeader("127.0.0.1:8787"));
        check("host 192.168.1.50", CompanionWebServer.isAllowedHostHeader("192.168.1.50:8787"));
        check("host 10.0.0.5", CompanionWebServer.isAllowedHostHeader("10.0.0.5:8787"));
        check("host 172.16.0.1", CompanionWebServer.isAllowedHostHeader("172.16.0.1:8787"));
        check("host [::1]:8787", CompanionWebServer.isAllowedHostHeader("[::1]:8787"));
        check("host reject external domain", !CompanionWebServer.isAllowedHostHeader("evil.example.com:8787"));
        check("host reject public IP", !CompanionWebServer.isAllowedHostHeader("8.8.8.8:8787"));
        check("host reject 172.32.x", !CompanionWebServer.isAllowedHostHeader("172.32.0.1:8787"));
        check("host reject bad port", !CompanionWebServer.isAllowedHostHeader("127.0.0.1:99999"));
        check("host reject trailing junk", !CompanionWebServer.isAllowedHostHeader("127.0.0.1:8787:80"));

        // Package name validation
        check("pkg valid", CompanionWebServer.isValidPackageName("com.dursun.atvlauncher"));
        check("pkg reject traversal", !CompanionWebServer.isValidPackageName("../evil"));
        check("pkg reject csv", !CompanionWebServer.isValidPackageName("com.a,com.b"));
        check("pkg reject slash", !CompanionWebServer.isValidPackageName("com.a/b"));
        check("pkg reject single segment", !CompanionWebServer.isValidPackageName("singlepkg"));

        // Constant-time equals
        check("ct equal", CompanionWebServer.constantTimeEquals("4829", "4829"));
        check("ct diff", !CompanionWebServer.constantTimeEquals("4829", "4828"));
        check("ct null", !CompanionWebServer.constantTimeEquals("4829", null));

        // Image magic bytes
        byte[] jpeg = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0, 0, 0, 0, 0, 0, 0, 0, 0};
        byte[] png = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};
        byte[] webp = new byte[]{'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P'};
        byte[] html = "<html>evil</html>".getBytes("UTF-8");
        check("magic jpeg", CompanionWebServer.isValidImageMagic(jpeg));
        check("magic png", CompanionWebServer.isValidImageMagic(png));
        check("magic webp", CompanionWebServer.isValidImageMagic(webp));
        check("magic reject html", !CompanionWebServer.isValidImageMagic(html));

        // Client IP allowlist
        check("client loopback allowed", CompanionWebServer.isAllowedClientAddress(InetAddress.getByName("127.0.0.1")));
        check("client lan allowed", CompanionWebServer.isAllowedClientAddress(InetAddress.getByName("192.168.1.20")));
        check("client public rejected", !CompanionWebServer.isAllowedClientAddress(InetAddress.getByName("8.8.8.8")));

        // XSS & query ?pin= guard in Web UI HTML
        String webUi = CompanionWebServer.buildWebUiHtml();
        check("webui no innerHTML", !webUi.contains("innerHTML"));
        check("webui no ?pin= query", !webUi.contains("?pin="));
        check("webui uses textContent", webUi.contains("textContent"));
    }

    private static void testWeatherAndBingUrlAllowlists() {
        check("bing valid", DynamicWallpaperEngine.isAllowedBingUrl("https://www.bing.com/th?id=OHR.Test.jpg"));
        check("bing reject http", !DynamicWallpaperEngine.isAllowedBingUrl("http://www.bing.com/th?id=1"));
        check("bing reject evil", !DynamicWallpaperEngine.isAllowedBingUrl("https://bing.com.evil.com/x.jpg"));
        check("bing reject userinfo", !DynamicWallpaperEngine.isAllowedBingUrl("https://www.bing.com@evil.com/x.jpg"));

        check("weather open-meteo valid",
                WeatherWidgetHelper.isAllowedWeatherUrl("https://api.open-meteo.com/v1/forecast?latitude=41.0&longitude=29.0"));
        check("weather geocoding valid",
                WeatherWidgetHelper.isAllowedWeatherUrl("https://geocoding-api.open-meteo.com/v1/search?name=Istanbul"));
        check("weather ipwho valid",
                WeatherWidgetHelper.isAllowedWeatherUrl("https://ipwho.is/"));
        check("weather geojs valid",
                WeatherWidgetHelper.isAllowedWeatherUrl("https://get.geojs.io/v1/ip/geo.json"));
        check("weather reject http",
                !WeatherWidgetHelper.isAllowedWeatherUrl("http://api.open-meteo.com/v1/forecast"));
        check("weather reject evil",
                !WeatherWidgetHelper.isAllowedWeatherUrl("https://evil.example.com/v1/forecast"));
        check("weather reject userinfo",
                !WeatherWidgetHelper.isAllowedWeatherUrl("https://api.open-meteo.com@evil.com/v1/forecast"));
        check("weather reject non-443 port",
                !WeatherWidgetHelper.isAllowedWeatherUrl("https://api.open-meteo.com:8080/v1/forecast"));
        check("weather allow explicit 443 port",
                WeatherWidgetHelper.isAllowedWeatherUrl("https://api.open-meteo.com:443/v1/forecast"));
    }

    private static void testOemAppFilterHeuristics() {
        check("oem filter setupwizard",
                OemAppFilter.matchesOemUtilityHeuristic("com.google.android.tungsten.setupwraith", "MainActivity"));
        check("oem filter factorytest",
                OemAppFilter.matchesOemUtilityHeuristic("com.mediatek.camera.factorytest", "MainActivity"));
        check("oem filter test activity suffix",
                OemAppFilter.matchesOemUtilityHeuristic("com.vendor.tool", "com.vendor.tool.FactoryTestActivity"));
        check("oem preserve settings",
                !OemAppFilter.matchesOemUtilityHeuristic("com.android.tv.settings", "MainActivity"));
        check("oem preserve mediacenter",
                !OemAppFilter.matchesOemUtilityHeuristic("com.vendor.mediacenter", "MainActivity"));
        check("oem preserve livetv",
                !OemAppFilter.matchesOemUtilityHeuristic("com.vendor.livetv", "MainActivity"));
    }

    private static void testLabelNormalizer() {
        check("label settings -> TV Ayarları",
                "TV Ayarları".equals(LabelNormalizer.normalize("Settings", "com.android.tv.settings", true, null)));
        check("label mediacenter -> Medya Merkezi",
                "Medya Merkezi".equals(LabelNormalizer.normalize("MediaCenter", "com.vendor.mediacenter", true, null)));
        check("label preserve YouTube brand",
                "YouTube".equals(LabelNormalizer.normalize("YouTube", "com.google.android.youtube.tv", false, null)));
        check("label preserve SmartTube brand",
                "SmartTube".equals(LabelNormalizer.normalize("SmartTube", "com.liskovsoft.smarttubetv", false, null)));
    }

    private static void testL10nCompleteness() {
        Map<String, String[]> table = L10n.getTableSnapshotForTest();
        check("l10n non-empty", table != null && table.size() >= 100);
        if (table != null) {
            for (Map.Entry<String, String[]> e : table.entrySet()) {
                String k = e.getKey();
                String[] vals = e.getValue();
                boolean ok = vals != null && vals.length == 3
                        && vals[0] != null && !vals[0].trim().isEmpty()
                        && vals[1] != null && !vals[1].trim().isEmpty()
                        && vals[2] != null && !vals[2].trim().isEmpty();
                check("l10n TR/EN/DE complete for '" + k + "'", ok);
            }
        }
    }
}
