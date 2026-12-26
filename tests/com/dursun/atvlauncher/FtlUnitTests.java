package com.dursun.atvlauncher;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.StringReader;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import javax.net.ssl.HttpsURLConnection;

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
        testOtaRedirectValidation();
        testOtaSha256ParsingAndVerification();
        testOtaApkFileProviderSecurity();
        testOtaEndToEndLocalHttpPipeline();
        testPinHashingAndVerification();
        testCompanionWebServerSecurity();
        testCompanionWebServerLocalization();
        testTileSanitizePkg();
        testWeatherAndBingUrlAllowlists();
        testOemAppFilterHeuristics();
        testLabelNormalizer();
        testL10nCompleteness();
        testVisualExcellencePalettesAndMonograms();
        testIptvM3uParser();
        testIptvXtreamClient();
        testIptvRepositoryTsvAndIsolation();
        testIptvStreamHelperAndExoPlayerDeps();
        testGoogleTvLayoutAndCircleAspect();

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

        UpdateChecker.CheckResult otaReady = UpdateChecker.buildReleaseInfo(
                "v12.4",
                "Fast TV Launcher v12.4",
                "OTA release",
                "https://github.com/dursuntokgoz/Fast-TV-Launcher/releases/tag/v12.4",
                "Fast-TV-Launcher-v12.4.apk",
                "https://github.com/dursuntokgoz/Fast-TV-Launcher/releases/download/v12.4/Fast-TV-Launcher-v12.4.apk",
                1650000L,
                "https://github.com/dursuntokgoz/Fast-TV-Launcher/releases/download/v12.4/SHA256SUMS.txt",
                "2026-12-20T00:00:00Z",
                "12.3");
        check("release info otaReady canInAppOta", otaReady.canInAppOta());
        check("release info sha256SumsUrl preserved", otaReady.sha256SumsUrl.endsWith("/SHA256SUMS.txt"));

        UpdateChecker.CheckResult otaEvilSums = UpdateChecker.buildReleaseInfo(
                "v12.4", "v12.4", "",
                "https://github.com/dursuntokgoz/Fast-TV-Launcher/releases/tag/v12.4",
                "Fast-TV-Launcher-v12.4.apk",
                "https://github.com/dursuntokgoz/Fast-TV-Launcher/releases/download/v12.4/Fast-TV-Launcher-v12.4.apk",
                1650000L,
                "https://evil.example.com/SHA256SUMS.txt",
                "", "12.3");
        check("release info unsafe sha256SumsUrl stripped", otaEvilSums.sha256SumsUrl.isEmpty());
        check("release info missing sums disables OTA", !otaEvilSums.canInAppOta());
    }

    private static void testOtaRedirectValidation() {
        check("ota redirect 301/302/303/307/308",
                OtaUpdateManager.isRedirectStatus(301)
                        && OtaUpdateManager.isRedirectStatus(302)
                        && OtaUpdateManager.isRedirectStatus(303)
                        && OtaUpdateManager.isRedirectStatus(307)
                        && OtaUpdateManager.isRedirectStatus(308));
        check("ota non-redirect 200/304/404",
                !OtaUpdateManager.isRedirectStatus(200)
                        && !OtaUpdateManager.isRedirectStatus(304)
                        && !OtaUpdateManager.isRedirectStatus(404));

        String base = "https://github.com/dursuntokgoz/Fast-TV-Launcher/releases/download/v12.3/Fast-TV-Launcher-v12.3.apk";
        String objHop = OtaUpdateManager.resolveAndValidateRedirect(
                base, "https://objects.githubusercontent.com/github-production-release-asset/12345.apk?sig=abc");
        check("ota redirect objects.githubusercontent.com allowed",
                objHop != null && objHop.startsWith("https://objects.githubusercontent.com/"));

        String relAssetsHop = OtaUpdateManager.resolveAndValidateRedirect(
                base, "https://release-assets.githubusercontent.com/github-production-release-asset/12345.apk");
        check("ota redirect release-assets.githubusercontent.com allowed",
                relAssetsHop != null && relAssetsHop.startsWith("https://release-assets.githubusercontent.com/"));

        String relPathHop = OtaUpdateManager.resolveAndValidateRedirect(base, "/dursuntokgoz/Fast-TV-Launcher/releases/download/v12.3/other.apk");
        check("ota redirect relative path on github.com allowed",
                "https://github.com/dursuntokgoz/Fast-TV-Launcher/releases/download/v12.3/other.apk".equals(relPathHop));

        check("ota redirect reject http downgrade",
                OtaUpdateManager.resolveAndValidateRedirect(base, "http://objects.githubusercontent.com/a.apk") == null);
        check("ota redirect reject untrusted host",
                OtaUpdateManager.resolveAndValidateRedirect(base, "https://evil.example.com/a.apk") == null);
        check("ota redirect reject subdomain spoof",
                OtaUpdateManager.resolveAndValidateRedirect(base, "https://github.com.evil.example.com/a.apk") == null);
        check("ota redirect reject userinfo spoof",
                OtaUpdateManager.resolveAndValidateRedirect(base, "https://github.com@evil.example.com/a.apk") == null);
        check("ota redirect reject non-443 port",
                OtaUpdateManager.resolveAndValidateRedirect(base, "https://objects.githubusercontent.com:8443/a.apk") == null);
        check("ota redirect reject null/empty",
                OtaUpdateManager.resolveAndValidateRedirect(base, null) == null
                        && OtaUpdateManager.resolveAndValidateRedirect(base, "   ") == null);
    }

    private static void testOtaSha256ParsingAndVerification() throws Exception {
        String validHash = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
        String upperHash = validHash.toUpperCase();

        check("sha256 valid 64 hex", OtaUpdateManager.isValidSha256Hex(validHash));
        check("sha256 valid uppercase", OtaUpdateManager.isValidSha256Hex(upperHash));
        check("sha256 reject 63 chars", !OtaUpdateManager.isValidSha256Hex(validHash.substring(0, 63)));
        check("sha256 reject non-hex", !OtaUpdateManager.isValidSha256Hex("g" + validHash.substring(1)));
        check("sha256 reject null", !OtaUpdateManager.isValidSha256Hex(null));

        String sums1 = "# Release checksums\r\n"
                + upperHash + "  Fast-TV-Launcher-v12.3.apk\r\n"
                + "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa  other.apk\n";
        check("parse sha256sum standard",
                validHash.equals(OtaUpdateManager.parseExpectedSha256(sums1, "Fast-TV-Launcher-v12.3.apk")));
        check("parse sha256sum binary asterisk",
                validHash.equals(OtaUpdateManager.parseExpectedSha256(validHash + " *Fast-TV-Launcher-v12.3.apk", "Fast-TV-Launcher-v12.3.apk")));
        check("parse sha256sum dot-slash",
                validHash.equals(OtaUpdateManager.parseExpectedSha256(validHash + "  ./Fast-TV-Launcher-v12.3.apk", "Fast-TV-Launcher-v12.3.apk")));
        check("parse sha256sum utf8 BOM",
                validHash.equals(OtaUpdateManager.parseExpectedSha256("\uFEFF" + validHash + "  Fast-TV-Launcher-v12.3.apk\n", "Fast-TV-Launcher-v12.3.apk")));
        check("parse sha256sum wrong filename -> null",
                OtaUpdateManager.parseExpectedSha256(sums1, "missing.apk") == null);
        check("parse sha256sum malformed hash -> null",
                OtaUpdateManager.parseExpectedSha256("notahash  Fast-TV-Launcher-v12.3.apk", "Fast-TV-Launcher-v12.3.apk") == null);

        check("ct sha256 verify equal (case-insensitive)",
                OtaUpdateManager.verifySha256HexConstantTime(upperHash, validHash));
        check("ct sha256 verify mismatch",
                !OtaUpdateManager.verifySha256HexConstantTime(validHash, "f" + validHash.substring(1)));
        check("ct sha256 verify malformed",
                !OtaUpdateManager.verifySha256HexConstantTime("short", validHash));

        // Verify computeFileSha256Hex against known SHA-256
        File tmpDir = Files.createTempDirectory("ftl-sha-test").toFile();
        File f = new File(tmpDir, "sample.bin");
        try {
            byte[] payload = "Fast TV Launcher OTA SHA-256 test payload".getBytes("UTF-8");
            try (FileOutputStream fos = new FileOutputStream(f)) {
                fos.write(payload);
            }
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] dig = md.digest(payload);
            StringBuilder exp = new StringBuilder();
            for (byte b : dig) exp.append(String.format("%02x", b & 0xFF));
            String actual = OtaUpdateManager.computeFileSha256Hex(f);
            check("computeFileSha256Hex matches MessageDigest", exp.toString().equals(actual));
        } finally {
            f.delete();
            tmpDir.delete();
        }

        check("percent 0/100", OtaUpdateManager.computePercent(0, 100) == 0);
        check("percent 50/100", OtaUpdateManager.computePercent(50, 100) == 50);
        check("percent clamp >100", OtaUpdateManager.computePercent(250, 100) == 100);
        check("percent unknown total", OtaUpdateManager.computePercent(50, 0) == -1);
    }

    private static void testOtaApkFileProviderSecurity() throws Exception {
        check("provider valid authority & path",
                OtaApkFileProvider.isValidOtaUriPath(OtaApkFileProvider.AUTHORITY, OtaApkFileProvider.URI_PATH));
        check("provider reject wrong authority",
                !OtaApkFileProvider.isValidOtaUriPath("com.evil.provider", OtaApkFileProvider.URI_PATH));
        check("provider reject traversal path",
                !OtaApkFileProvider.isValidOtaUriPath(OtaApkFileProvider.AUTHORITY, "/apk/../shared_prefs/atv.xml"));
        check("provider reject other filename",
                !OtaApkFileProvider.isValidOtaUriPath(OtaApkFileProvider.AUTHORITY, "/apk/other.apk"));
        check("provider reject null",
                !OtaApkFileProvider.isValidOtaUriPath(null, null));

        check("provider mode r allowed", OtaApkFileProvider.isValidOpenMode("r"));
        check("provider mode w rejected", !OtaApkFileProvider.isValidOpenMode("w"));
        check("provider mode rw rejected", !OtaApkFileProvider.isValidOpenMode("rw"));
        check("provider mode rwt rejected", !OtaApkFileProvider.isValidOpenMode("rwt"));
        check("provider mode null rejected", !OtaApkFileProvider.isValidOpenMode(null));

        File tmpDir = Files.createTempDirectory("ftl-provider-test").toFile();
        File secretInDir = new File(tmpDir, "secret.txt");
        File symlinkFile = new File(tmpDir, OtaApkFileProvider.OTA_APK_FILENAME);
        try {
            File okFile = new File(tmpDir, OtaApkFileProvider.OTA_APK_FILENAME);
            File otherFile = new File(tmpDir, "other.apk");
            File escapeFile = new File(tmpDir, "../ftl-update.apk");
            check("provider canonical child ok", OtaApkFileProvider.isCanonicalChildFile(tmpDir, okFile));
            check("provider canonical reject sibling", !OtaApkFileProvider.isCanonicalChildFile(tmpDir, otherFile));
            check("provider canonical reject escape", !OtaApkFileProvider.isCanonicalChildFile(tmpDir, escapeFile));

            // Symlink inside otaDir pointing to another file inside otaDir MUST be rejected
            try (FileOutputStream fos = new FileOutputStream(secretInDir)) {
                fos.write("secret".getBytes("UTF-8"));
            }
            Path symPath = Files.createSymbolicLink(symlinkFile.toPath(), secretInDir.toPath());
            check("provider canonical reject intra-dir symlink",
                    !OtaApkFileProvider.isCanonicalChildFile(tmpDir, symPath.toFile()));
        } finally {
            symlinkFile.delete();
            secretInDir.delete();
            tmpDir.delete();
        }
    }

    private static void testOtaEndToEndLocalHttpPipeline() throws Exception {
        final byte[] goodApkBytes = new byte[4096];
        for (int i = 0; i < goodApkBytes.length; i++) {
            goodApkBytes[i] = (byte) ((i * 31 + 7) & 0xFF);
        }
        final byte[] tamperedApkBytes = goodApkBytes.clone();
        tamperedApkBytes[123] ^= 0xFF;

        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] dig = md.digest(goodApkBytes);
        StringBuilder sb = new StringBuilder();
        for (byte b : dig) sb.append(String.format("%02x", b & 0xFF));
        final String goodSha256 = sb.toString();
        final String sumsBody = goodSha256 + "  Fast-TV-Launcher-v12.3.apk\n";

        final ServerSocket server = new ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"));
        final int port = server.getLocalPort();
        final AtomicBoolean running = new AtomicBoolean(true);
        final AtomicReference<String> lastAcceptEncoding = new AtomicReference<>("");

        Thread serverThread = new Thread(new Runnable() {
            @Override
            public void run() {
                while (running.get() && !server.isClosed()) {
                    try {
                        Socket s = server.accept();
                        try {
                            s.setSoTimeout(3000);
                            InputStream in = s.getInputStream();
                            StringBuilder req = new StringBuilder();
                            int c;
                            while ((c = in.read()) != -1) {
                                req.append((char) c);
                                if (req.length() >= 4 && req.substring(req.length() - 4).equals("\r\n\r\n")) {
                                    break;
                                }
                            }
                            String reqStr = req.toString();
                            String[] reqLines = reqStr.split("\r\n");
                            for (String rl : reqLines) {
                                if (rl.toLowerCase().startsWith("accept-encoding:")) {
                                    lastAcceptEncoding.set(rl.substring("accept-encoding:".length()).trim());
                                }
                            }
                            String firstLine = reqLines[0];
                            String path = firstLine.split(" ").length > 1 ? firstLine.split(" ")[1] : "/";
                            OutputStream out = s.getOutputStream();

                            if ("/sums".equals(path)) {
                                String resp = "HTTP/1.1 302 Found\r\nLocation: http://127.0.0.1:" + port + "/sums-final\r\nContent-Length: 0\r\nConnection: close\r\n\r\n";
                                out.write(resp.getBytes("UTF-8"));
                            } else if ("/sums-final".equals(path)) {
                                byte[] b = sumsBody.getBytes("UTF-8");
                                String hdr = "HTTP/1.1 200 OK\r\nContent-Length: " + b.length + "\r\nConnection: close\r\n\r\n";
                                out.write(hdr.getBytes("UTF-8"));
                                out.write(b);
                            } else if ("/sums-503".equals(path)) {
                                String resp = "HTTP/1.1 503 Service Unavailable\r\nContent-Length: 0\r\nConnection: close\r\n\r\n";
                                out.write(resp.getBytes("UTF-8"));
                            } else if ("/sums-huge".equals(path)) {
                                int sz = OtaUpdateManager.MAX_SHA256SUMS_BYTES + 4096;
                                String hdr = "HTTP/1.1 200 OK\r\nContent-Length: " + sz + "\r\nConnection: close\r\n\r\n";
                                out.write(hdr.getBytes("UTF-8"));
                                out.write(new byte[sz]);
                            } else if ("/apk".equals(path)) {
                                String resp = "HTTP/1.1 302 Found\r\nLocation: /apk-hop2\r\nContent-Length: 0\r\nConnection: close\r\n\r\n";
                                out.write(resp.getBytes("UTF-8"));
                            } else if ("/apk-hop2".equals(path)) {
                                String resp = "HTTP/1.1 302 Found\r\nLocation: http://127.0.0.1:" + port + "/apk-final\r\nContent-Length: 0\r\nConnection: close\r\n\r\n";
                                out.write(resp.getBytes("UTF-8"));
                            } else if ("/apk-final".equals(path)) {
                                String hdr = "HTTP/1.1 200 OK\r\nContent-Length: " + goodApkBytes.length + "\r\nConnection: close\r\n\r\n";
                                out.write(hdr.getBytes("UTF-8"));
                                out.write(goodApkBytes);
                            } else if ("/apk-tampered".equals(path)) {
                                String hdr = "HTTP/1.1 200 OK\r\nContent-Length: " + tamperedApkBytes.length + "\r\nConnection: close\r\n\r\n";
                                out.write(hdr.getBytes("UTF-8"));
                                out.write(tamperedApkBytes);
                            } else if ("/apk-no-cl".equals(path)) {
                                String hdr = "HTTP/1.1 200 OK\r\nConnection: close\r\n\r\n";
                                out.write(hdr.getBytes("UTF-8"));
                                out.write(goodApkBytes);
                            } else if ("/apk-evil-redir".equals(path)) {
                                String resp = "HTTP/1.1 302 Found\r\nLocation: https://evil.example.com/pwn.apk\r\nContent-Length: 0\r\nConnection: close\r\n\r\n";
                                out.write(resp.getBytes("UTF-8"));
                            } else if ("/apk-loop".equals(path)) {
                                String resp = "HTTP/1.1 302 Found\r\nLocation: /apk-loop\r\nContent-Length: 0\r\nConnection: close\r\n\r\n";
                                out.write(resp.getBytes("UTF-8"));
                            } else {
                                String resp = "HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n";
                                out.write(resp.getBytes("UTF-8"));
                            }
                            out.flush();
                        } finally {
                            try { s.close(); } catch (Exception ignored) {}
                        }
                    } catch (Exception ignored) {}
                }
            }
        });
        serverThread.setDaemon(true);
        serverThread.start();

        final String baseUrl = "http://127.0.0.1:" + port;
        OtaUpdateManager.UrlValidator localOnlyValidator = new OtaUpdateManager.UrlValidator() {
            @Override
            public boolean isAllowed(String url) {
                return url != null && url.startsWith(baseUrl + "/");
            }
        };
        OtaUpdateManager.PackageArchiveVerifier passPkg = new OtaUpdateManager.PackageArchiveVerifier() {
            @Override
            public boolean isExpectedPackage(File apkFile) {
                return apkFile != null && apkFile.exists();
            }
        };
        OtaUpdateManager.PackageArchiveVerifier rejectPkg = new OtaUpdateManager.PackageArchiveVerifier() {
            @Override
            public boolean isExpectedPackage(File apkFile) {
                return false;
            }
        };

        File otaDir = Files.createTempDirectory("ftl-ota-e2e").toFile();
        try {
            // 1. Happy path with multi-hop 302 redirects + SHA-256 verify
            final List<OtaUpdateManager.Phase> phases = new ArrayList<>();
            OtaUpdateManager.DownloadListener listener = new OtaUpdateManager.DownloadListener() {
                @Override
                public void onProgress(OtaUpdateManager.Phase phase, long downloadedBytes, long totalBytes) {
                    if (!phases.contains(phase)) phases.add(phase);
                }
                @Override public void onVerified(File verifiedApk, String sha256Hex) {}
                @Override public void onError(OtaUpdateManager.ErrorCode errorCode, String detail) {}
            };
            OtaUpdateManager.OtaPipelineResult okRes = OtaUpdateManager.executeDownloadAndVerifySync(
                    otaDir, "Fast-TV-Launcher-v12.3.apk", baseUrl + "/apk", goodApkBytes.length,
                    baseUrl + "/sums", "FTL-Test/12.3", OtaUpdateManager.MAX_APK_BYTES,
                    localOnlyValidator, passPkg, new OtaUpdateManager.DownloadHandle(), listener);
            check("ota e2e happy path succeeds", okRes.success);
            check("ota e2e happy path sha256 matches", goodSha256.equals(okRes.sha256Hex));
            check("ota e2e final apk created", okRes.verifiedApk != null && okRes.verifiedApk.length() == goodApkBytes.length);
            check("ota e2e tmp cleaned up", !new File(otaDir, OtaApkFileProvider.OTA_APK_FILENAME + ".tmp").exists());
            check("ota e2e all 4 phases emitted",
                    phases.contains(OtaUpdateManager.Phase.FETCHING_CHECKSUM)
                            && phases.contains(OtaUpdateManager.Phase.DOWNLOADING_APK)
                            && phases.contains(OtaUpdateManager.Phase.VERIFYING_SHA256)
                            && phases.contains(OtaUpdateManager.Phase.READY_TO_INSTALL));

            // 2. Tampered APK -> CHECKSUM_MISMATCH + tmp cleanup + stale finalApk purged
            check("ota e2e sends Accept-Encoding identity", "identity".equalsIgnoreCase(lastAcceptEncoding.get()));
            OtaUpdateManager.OtaPipelineResult badHashRes = OtaUpdateManager.executeDownloadAndVerifySync(
                    otaDir, "Fast-TV-Launcher-v12.3.apk", baseUrl + "/apk-tampered", tamperedApkBytes.length,
                    baseUrl + "/sums", "FTL-Test/12.3", OtaUpdateManager.MAX_APK_BYTES,
                    localOnlyValidator, passPkg, new OtaUpdateManager.DownloadHandle(), null);
            check("ota e2e tampered apk rejected",
                    !badHashRes.success && badHashRes.errorCode == OtaUpdateManager.ErrorCode.CHECKSUM_MISMATCH);
            check("ota e2e tampered tmp deleted", !new File(otaDir, OtaApkFileProvider.OTA_APK_FILENAME + ".tmp").exists());
            check("ota e2e stale final apk purged on failed download",
                    !new File(otaDir, OtaApkFileProvider.OTA_APK_FILENAME).exists());

            // 3. Blocked redirect host -> REDIRECT_BLOCKED
            OtaUpdateManager.OtaPipelineResult redirBlocked = OtaUpdateManager.executeDownloadAndVerifySync(
                    otaDir, "Fast-TV-Launcher-v12.3.apk", baseUrl + "/apk-evil-redir", goodApkBytes.length,
                    baseUrl + "/sums", "FTL-Test/12.3", OtaUpdateManager.MAX_APK_BYTES,
                    localOnlyValidator, passPkg, new OtaUpdateManager.DownloadHandle(), null);
            check("ota e2e evil redirect blocked",
                    !redirBlocked.success && redirBlocked.errorCode == OtaUpdateManager.ErrorCode.REDIRECT_BLOCKED);

            // 4. Redirect loop -> REDIRECT_BLOCKED
            OtaUpdateManager.OtaPipelineResult redirLoop = OtaUpdateManager.executeDownloadAndVerifySync(
                    otaDir, "Fast-TV-Launcher-v12.3.apk", baseUrl + "/apk-loop", goodApkBytes.length,
                    baseUrl + "/sums", "FTL-Test/12.3", OtaUpdateManager.MAX_APK_BYTES,
                    localOnlyValidator, passPkg, new OtaUpdateManager.DownloadHandle(), null);
            check("ota e2e redirect loop blocked",
                    !redirLoop.success && redirLoop.errorCode == OtaUpdateManager.ErrorCode.REDIRECT_BLOCKED);

            // 5. Oversized APK (> maxApkBytes cap) -> FILE_TOO_LARGE + tmp cleanup
            OtaUpdateManager.OtaPipelineResult tooLarge = OtaUpdateManager.executeDownloadAndVerifySync(
                    otaDir, "Fast-TV-Launcher-v12.3.apk", baseUrl + "/apk", goodApkBytes.length,
                    baseUrl + "/sums", "FTL-Test/12.3", 1024L,
                    localOnlyValidator, passPkg, new OtaUpdateManager.DownloadHandle(), null);
            check("ota e2e oversized apk rejected",
                    !tooLarge.success && tooLarge.errorCode == OtaUpdateManager.ErrorCode.FILE_TOO_LARGE);
            check("ota e2e oversized tmp deleted", !new File(otaDir, OtaApkFileProvider.OTA_APK_FILENAME + ".tmp").exists());

            // 5b. Oversized APK without Content-Length header -> FILE_TOO_LARGE + tmp cleanup
            OtaUpdateManager.OtaPipelineResult tooLargeStream = OtaUpdateManager.executeDownloadAndVerifySync(
                    otaDir, "Fast-TV-Launcher-v12.3.apk", baseUrl + "/apk-no-cl", 0L,
                    baseUrl + "/sums", "FTL-Test/12.3", 1024L,
                    localOnlyValidator, passPkg, new OtaUpdateManager.DownloadHandle(), null);
            check("ota e2e oversized stream without CL rejected",
                    !tooLargeStream.success && tooLargeStream.errorCode == OtaUpdateManager.ErrorCode.FILE_TOO_LARGE);
            check("ota e2e oversized stream tmp deleted", !new File(otaDir, OtaApkFileProvider.OTA_APK_FILENAME + ".tmp").exists());

            // 6. Wrong package ID -> INVALID_PACKAGE + tmp cleanup
            OtaUpdateManager.OtaPipelineResult wrongPkg = OtaUpdateManager.executeDownloadAndVerifySync(
                    otaDir, "Fast-TV-Launcher-v12.3.apk", baseUrl + "/apk", goodApkBytes.length,
                    baseUrl + "/sums", "FTL-Test/12.3", OtaUpdateManager.MAX_APK_BYTES,
                    localOnlyValidator, rejectPkg, new OtaUpdateManager.DownloadHandle(), null);
            check("ota e2e mismatched package rejected",
                    !wrongPkg.success && wrongPkg.errorCode == OtaUpdateManager.ErrorCode.INVALID_PACKAGE);
            check("ota e2e mismatched pkg tmp deleted", !new File(otaDir, OtaApkFileProvider.OTA_APK_FILENAME + ".tmp").exists());

            // 7. Missing SHA256SUMS.txt (404) -> CHECKSUM_MISSING; 503 -> NETWORK_ERROR; oversized -> FILE_TOO_LARGE
            OtaUpdateManager.OtaPipelineResult missingSums = OtaUpdateManager.executeDownloadAndVerifySync(
                    otaDir, "Fast-TV-Launcher-v12.3.apk", baseUrl + "/apk", goodApkBytes.length,
                    baseUrl + "/missing-sums", "FTL-Test/12.3", OtaUpdateManager.MAX_APK_BYTES,
                    localOnlyValidator, passPkg, new OtaUpdateManager.DownloadHandle(), null);
            check("ota e2e missing sums rejected",
                    !missingSums.success && missingSums.errorCode == OtaUpdateManager.ErrorCode.CHECKSUM_MISSING);

            OtaUpdateManager.OtaPipelineResult sums503 = OtaUpdateManager.executeDownloadAndVerifySync(
                    otaDir, "Fast-TV-Launcher-v12.3.apk", baseUrl + "/apk", goodApkBytes.length,
                    baseUrl + "/sums-503", "FTL-Test/12.3", OtaUpdateManager.MAX_APK_BYTES,
                    localOnlyValidator, passPkg, new OtaUpdateManager.DownloadHandle(), null);
            check("ota e2e 503 sums maps to NETWORK_ERROR",
                    !sums503.success && sums503.errorCode == OtaUpdateManager.ErrorCode.NETWORK_ERROR);

            OtaUpdateManager.OtaPipelineResult sumsHuge = OtaUpdateManager.executeDownloadAndVerifySync(
                    otaDir, "Fast-TV-Launcher-v12.3.apk", baseUrl + "/apk", goodApkBytes.length,
                    baseUrl + "/sums-huge", "FTL-Test/12.3", OtaUpdateManager.MAX_APK_BYTES,
                    localOnlyValidator, passPkg, new OtaUpdateManager.DownloadHandle(), null);
            check("ota e2e oversized sums maps to FILE_TOO_LARGE",
                    !sumsHuge.success && sumsHuge.errorCode == OtaUpdateManager.ErrorCode.FILE_TOO_LARGE);

            // 8. Cancelled handle -> CANCELLED (pre-cancelled AND cancelled during pkgVerifier before promote)
            OtaUpdateManager.DownloadHandle cancelledHandle = new OtaUpdateManager.DownloadHandle();
            cancelledHandle.cancel();
            OtaUpdateManager.OtaPipelineResult cancelledRes = OtaUpdateManager.executeDownloadAndVerifySync(
                    otaDir, "Fast-TV-Launcher-v12.3.apk", baseUrl + "/apk", goodApkBytes.length,
                    baseUrl + "/sums", "FTL-Test/12.3", OtaUpdateManager.MAX_APK_BYTES,
                    localOnlyValidator, passPkg, cancelledHandle, null);
            check("ota e2e cancelled handle rejected",
                    !cancelledRes.success && cancelledRes.errorCode == OtaUpdateManager.ErrorCode.CANCELLED);

            final OtaUpdateManager.DownloadHandle cancelMidVerify = new OtaUpdateManager.DownloadHandle();
            OtaUpdateManager.PackageArchiveVerifier cancellingVerifier = new OtaUpdateManager.PackageArchiveVerifier() {
                @Override
                public boolean isExpectedPackage(File apkFile) {
                    cancelMidVerify.cancel();
                    return true;
                }
            };
            OtaUpdateManager.OtaPipelineResult cancelledBeforePromote = OtaUpdateManager.executeDownloadAndVerifySync(
                    otaDir, "Fast-TV-Launcher-v12.3.apk", baseUrl + "/apk", goodApkBytes.length,
                    baseUrl + "/sums", "FTL-Test/12.3", OtaUpdateManager.MAX_APK_BYTES,
                    localOnlyValidator, cancellingVerifier, cancelMidVerify, null);
            check("ota e2e cancel before promote returns CANCELLED",
                    !cancelledBeforePromote.success
                            && cancelledBeforePromote.errorCode == OtaUpdateManager.ErrorCode.CANCELLED);
            check("ota e2e cancel before promote does not create final apk",
                    !new File(otaDir, OtaApkFileProvider.OTA_APK_FILENAME).exists()
                            && !new File(otaDir, OtaApkFileProvider.OTA_APK_FILENAME + ".tmp").exists());

            // 9. Mid-stream stalled socket cancellation unblocks promptly (<1s vs 10s stall)
            final ServerSocket stallServer = new ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"));
            ExecutorService stallExec = Executors.newCachedThreadPool();
            try {
                final CountDownLatch connected = new CountDownLatch(1);
                stallExec.execute(new Runnable() {
                    @Override
                    public void run() {
                        try (Socket acc = stallServer.accept()) {
                            acc.getOutputStream().write(new byte[]{1, 2, 3, 4});
                            acc.getOutputStream().flush();
                            connected.countDown();
                            Thread.sleep(10000L);
                        } catch (Exception ignored) {}
                    }
                });
                final OtaUpdateManager.DownloadHandle sockHandle = new OtaUpdateManager.DownloadHandle();
                final Socket clientSock = new Socket("127.0.0.1", stallServer.getLocalPort());
                clientSock.setSoTimeout(10000);
                sockHandle.setActiveSocket(clientSock);
                Future<Boolean> readerDone = stallExec.submit(new java.util.concurrent.Callable<Boolean>() {
                    @Override
                    public Boolean call() {
                        try {
                            InputStream is = clientSock.getInputStream();
                            byte[] b = new byte[64];
                            while (is.read(b) != -1) {}
                            return false;
                        } catch (Exception e) {
                            return sockHandle.isCancelled();
                        }
                    }
                });
                connected.await(3, TimeUnit.SECONDS);
                Thread.sleep(100L);
                long tCancel = System.nanoTime();
                sockHandle.cancel();
                boolean aborted = readerDone.get(3, TimeUnit.SECONDS);
                long abortMs = (System.nanoTime() - tCancel) / 1000000L;
                check("ota stalled socket cancel unblocks promptly (<1000ms)", aborted && abortMs < 1000L);

                // TrackingSSLSocketFactory rejects new socket creation once handle is cancelled
                OtaUpdateManager.TrackingSSLSocketFactory tsf = new OtaUpdateManager.TrackingSSLSocketFactory(
                        HttpsURLConnection.getDefaultSSLSocketFactory(), sockHandle);
                boolean threwOnCancelled = false;
                try {
                    Socket s = tsf.createSocket();
                    s.close();
                } catch (Exception expected) {
                    threwOnCancelled = true;
                }
                check("ota TrackingSSLSocketFactory rejects cancelled handle", threwOnCancelled);
            } finally {
                try { stallServer.close(); } catch (Exception ignored) {}
                stallExec.shutdownNow();
            }
        } finally {
            running.set(false);
            try { server.close(); } catch (Exception ignored) {}
            File[] leftover = otaDir.listFiles();
            if (leftover != null) {
                for (File lf : leftover) lf.delete();
            }
            otaDir.delete();
        }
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

    private static void testCompanionWebServerLocalization() {
        String tr = CompanionWebServer.buildWebUiHtmlForLang(L10n.LANG_TR);
        String en = CompanionWebServer.buildWebUiHtmlForLang(L10n.LANG_EN);
        String de = CompanionWebServer.buildWebUiHtmlForLang(L10n.LANG_DE);

        check("webui TR localized", tr.contains("lang='tr'") && tr.contains("Bağlan") && tr.contains("Araçlar"));
        check("webui EN localized & XSS-safe",
                en.contains("lang='en'") && en.contains("Connect") && en.contains("Tools")
                        && en.contains("Download JSON Backup") && en.contains("Upload Wallpaper")
                        && !en.contains("Bağlan") && !en.contains("Araçlar")
                        && !en.contains("Duvar Kağıdı") && !en.contains("innerHTML") && !en.contains("?pin="));
        check("webui DE localized & XSS-safe",
                de.contains("lang='de'") && de.contains("Verbinden") && de.contains("Werkzeuge")
                        && de.contains("JSON-Backup laden") && de.contains("Hintergrund hochladen")
                        && !de.contains("Bağlan") && !de.contains("Araçlar")
                        && !de.contains("Duvar Kağıdı") && !de.contains("innerHTML") && !de.contains("?pin="));
    }

    private static void testTileSanitizePkg() {
        check("sanitize normal pkg", "com.example.app".equals(TileCustomizationStore.sanitizePkg("com.example.app")));
        check("sanitize traversal removes ..", !TileCustomizationStore.sanitizePkg("../../etc/passwd").contains(".."));
        check("sanitize leading dot stripped", !TileCustomizationStore.sanitizePkg(".hidden").startsWith("."));
        check("sanitize null -> unknown", "unknown".equals(TileCustomizationStore.sanitizePkg(null)));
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

    private static void testVisualExcellencePalettesAndMonograms() {
        check("v15.1 schema version == 5", ColorExtractor.STYLE_SCHEMA_VERSION == 5);
        int count = IconQualityInspector.getMonogramStyleCount();
        check("v13 monogram palette count == 8", count == 8);
        for (int i = 0; i < count; i++) {
            ColorExtractor.TileColorStyle s = IconQualityInspector.getMonogramStyleAt(i);
            check("palette[" + i + "] non-null", s != null);
            if (s == null) continue;
            check("palette[" + i + "] dark surface", !s.lightSurface);
            check("palette[" + i + "] no icon plate", !s.needsIconPlate);

            int tr = (s.topColor >> 16) & 0xFF;
            int tg = (s.topColor >> 8) & 0xFF;
            int tb = s.topColor & 0xFF;
            int tMax = Math.max(tr, Math.max(tg, tb));
            int tMin = Math.min(tr, Math.min(tg, tb));
            check("palette[" + i + "] top jewel chroma >= 20", (tMax - tMin) >= 20);
            check("palette[" + i + "] top green <= 95", tg <= 95);

            int br = (s.bottomColor >> 16) & 0xFF;
            int bg = (s.bottomColor >> 8) & 0xFF;
            int bb = s.bottomColor & 0xFF;
            int bMax = Math.max(br, Math.max(bg, bb));
            int bMin = Math.min(br, Math.min(bg, bb));
            check("palette[" + i + "] bottom jewel chroma >= 20", (bMax - bMin) >= 20);

            int sr = Math.min(255, Math.round(tr * 1.08f));
            int sg = Math.min(255, Math.round(tg * 1.08f));
            int sb = Math.min(255, Math.round(tb * 1.08f));
            boolean triggersGreenRobot = (sg > 110 && (sg - sr) > 35 && (sg - sb) > 35);
            check("palette[" + i + "] green-robot immune after 1.08x focus scale", !triggersGreenRobot && sg <= 110);
        }

        check("monogram null -> ?", "?".equals(IconQualityInspector.extractMonogramText(null)));
        check("monogram empty -> ?", "?".equals(IconQualityInspector.extractMonogramText("")));
        check("monogram spaces -> ?", "?".equals(IconQualityInspector.extractMonogramText("   ")));
        check("monogram Camera -> C", "C".equals(IconQualityInspector.extractMonogramText("Camera")));
        check("monogram İnat BOX -> İB", "İB".equals(IconQualityInspector.extractMonogramText("İnat BOX")));
        check("monogram Live TV -> LT", "LT".equals(IconQualityInspector.extractMonogramText("  Live   TV  ")));

        Map<String, String[]> table = L10n.getTableSnapshotForTest();
        String[] lanBadge = (table != null) ? table.get("web_studio_lan_badge") : null;
        check("l10n web_studio_lan_badge present in TR/EN/DE",
                lanBadge != null && lanBadge.length == 3
                        && !lanBadge[0].trim().isEmpty()
                        && !lanBadge[1].trim().isEmpty()
                        && !lanBadge[2].trim().isEmpty());
    }

    private static void testIptvM3uParser() throws Exception {
        check("m3u url allow http", IptvM3uParser.isAllowedStreamUrl("http://panel.example.com:8080/live/1.m3u8"));
        check("m3u url allow https", IptvM3uParser.isAllowedStreamUrl("https://cdn.example.com/stream.m3u8"));
        check("m3u url reject file", !IptvM3uParser.isAllowedStreamUrl("file:///etc/passwd"));
        check("m3u url reject content", !IptvM3uParser.isAllowedStreamUrl("content://com.android.provider/1"));
        check("m3u url reject javascript", !IptvM3uParser.isAllowedStreamUrl("javascript:alert(1)"));
        check("m3u url reject blank", !IptvM3uParser.isAllowedStreamUrl("   "));
        check("m3u url reject control char", !IptvM3uParser.isAllowedStreamUrl("http://example.com/\nfoo"));

        String sample = "\uFEFF#EXTM3U\n"
                + "#EXTINF:-1 tvg-id=\"trt1.tr\" tvg-name=\"TRT 1\" tvg-logo=\"https://cdn.example.com/trt1.png\" group-title=\"Ulusal, HD\" tvg-chno=\"1\",TRT 1 HD\n"
                + "#EXTVLCOPT:http-user-agent=CustomUA/1.0\n"
                + "#EXTVLCOPT:http-referrer=https://ref.example.com/\n"
                + "http://stream.example.com:8080/trt1.m3u8\n"
                + "#EXTINF:-1,Bad File Channel\n"
                + "file:///etc/passwd\n"
                + "#EXTINF:-1,NTV Spor\n"
                + "#EXTGRP:Spor\n"
                + "#KODIPROP:inputstream.adaptive.stream_headers=User-Agent=KodiUA&Referer=https://kodi.example.com/\n"
                + "https://stream.example.com/ntvspor.m3u8\n";

        List<IptvChannel> list = IptvM3uParser.parseString(sample);
        check("m3u parsed valid channel count == 2", list.size() == 2);
        if (list.size() == 2) {
            IptvChannel c1 = list.get(0);
            check("m3u c1 stable tvg-id", "id:trt1.tr".equals(c1.id));
            check("m3u c1 chno == 1", c1.number == 1);
            check("m3u c1 name after comma outside quotes", "TRT 1 HD".equals(c1.name));
            check("m3u c1 group preserves comma inside quotes", "Ulusal, HD".equals(c1.group));
            check("m3u c1 logo parsed", "https://cdn.example.com/trt1.png".equals(c1.logoUrl));
            check("m3u c1 vlc user-agent", "CustomUA/1.0".equals(c1.userAgent));
            check("m3u c1 vlc referer", "https://ref.example.com/".equals(c1.referer));

            IptvChannel c2 = list.get(1);
            check("m3u c2 url hash id", c2.id.startsWith("url:") && c2.id.length() == 44);
            check("m3u c2 extgrp parsed", "Spor".equals(c2.group));
            check("m3u c2 kodiprop ua", "KodiUA".equals(c2.userAgent));
            check("m3u c2 kodiprop referer", "https://kodi.example.com/".equals(c2.referer));
        }

        // Max channel cap enforcement
        StringBuilder many = new StringBuilder("#EXTM3U\n");
        for (int i = 1; i <= 10; i++) {
            many.append("#EXTINF:-1,CH ").append(i).append("\nhttp://example.com/").append(i).append(".m3u8\n");
        }
        List<IptvChannel> capped = IptvM3uParser.parse(
                new ByteArrayInputStream(many.toString().getBytes("UTF-8")),
                IptvM3uParser.MAX_M3U_BYTES,
                3);
        check("m3u max channel cap enforced (3)", capped.size() == 3);
    }

    private static void testIptvXtreamClient() {
        check("xtream normalize host:port",
                "http://panel.example.com:8080".equals(IptvXtreamClient.normalizeServer("panel.example.com:8080")));
        check("xtream normalize trailing slash",
                "http://panel.example.com:8080".equals(IptvXtreamClient.normalizeServer("http://panel.example.com:8080/")));
        check("xtream normalize strips path/query",
                "https://panel.example.com".equals(IptvXtreamClient.normalizeServer("https://panel.example.com/get.php?username=a")));
        check("xtream normalize reject file", IptvXtreamClient.normalizeServer("file:///etc/passwd") == null);
        check("xtream normalize reject javascript", IptvXtreamClient.normalizeServer("javascript:alert(1)") == null);
        check("xtream normalize reject userinfo", IptvXtreamClient.normalizeServer("http://user:pass@evil.com:8080") == null);

        IptvXtreamClient.Config fromGet = IptvXtreamClient.fromUrl(
                "http://tv.example.com:8080/get.php?username=alice&password=s3cr3t&type=m3u_plus&output=ts");
        check("xtream fromUrl get.php non-null", fromGet != null);
        if (fromGet != null) {
            check("xtream fromUrl server", "http://tv.example.com:8080".equals(fromGet.server));
            check("xtream fromUrl user", "alice".equals(fromGet.username));
            check("xtream fromUrl pass", "s3cr3t".equals(fromGet.password));
            check("xtream fromUrl ts mode", !fromGet.useHls);
        }

        IptvXtreamClient.Config fromApi = IptvXtreamClient.fromUrl(
                "https://tv.example.com/player_api.php?username=bob&password=pw");
        check("xtream fromUrl player_api non-null & default HLS", fromApi != null && fromApi.useHls);
        check("xtream fromUrl plain m3u returns null",
                IptvXtreamClient.fromUrl("https://example.com/playlist.m3u8") == null);

        IptvXtreamClient.Config hlsCfg = new IptvXtreamClient.Config("http://tv.example.com:8080", "a b", "p/w", true);
        String liveHls = IptvXtreamClient.buildLiveUrl(hlsCfg, 42L);
        check("xtream buildLiveUrl HLS & encoding",
                "http://tv.example.com:8080/live/a%20b/p%2Fw/42.m3u8".equals(liveHls));

        IptvXtreamClient.Config tsCfg = new IptvXtreamClient.Config("http://tv.example.com:8080", "u", "p", false);
        check("xtream buildLiveUrl TS",
                "http://tv.example.com:8080/live/u/p/99.ts".equals(IptvXtreamClient.buildLiveUrl(tsCfg, 99L)));
        check("xtream buildApiUrl action",
                "http://tv.example.com:8080/player_api.php?username=u&password=p&action=get_live_streams"
                        .equals(IptvXtreamClient.buildApiUrl(tsCfg, "get_live_streams")));
    }

    private static void testIptvRepositoryTsvAndIsolation() throws Exception {
        check("iptv prefs isolated from main launcher prefs",
                !"atv_launcher_prefs".equals(IptvRepository.IPTV_PREFS_NAME));

        List<IptvChannel> orig = new ArrayList<>();
        orig.add(new IptvChannel(
                "id:ch1", 1, "TRT\t1\nHD\\Test",
                "http://example.com/live/1.m3u8", "Ulusal\tHD",
                "https://example.com/logo.png", "UA/1", "https://ref.example.com", 101L));
        orig.add(new IptvChannel(
                "xt:202", 2, "Spor TV",
                "https://example.com/live/2.ts", "Spor",
                "", "", "", 202L));

        String tsv = IptvRepository.serializeChannelsToTsv(orig);
        List<IptvChannel> parsed = IptvRepository.parseChannelsFromTsv(new BufferedReader(new StringReader(tsv)));
        check("tsv round-trip count == 2", parsed.size() == 2);
        if (parsed.size() == 2) {
            IptvChannel p1 = parsed.get(0);
            check("tsv round-trip escaped name preserved", "TRT\t1\nHD\\Test".equals(p1.name));
            check("tsv round-trip escaped group preserved", "Ulusal\tHD".equals(p1.group));
            check("tsv round-trip streamId preserved", p1.streamId == 101L);
            check("tsv round-trip ua/referer preserved", "UA/1".equals(p1.userAgent) && "https://ref.example.com".equals(p1.referer));
        }
        check("virtual iptv pkg constant non-empty",
                "com.dursun.atvlauncher.virtual.iptv".equals(AppRepository.VIRTUAL_IPTV_PKG));
        check("iptv open channel list extra constant",
                "open_channel_list".equals(IptvPlayerActivity.EXTRA_OPEN_CHANNEL_LIST));
        check("iptv_virtual_app_name TR/EN/DE",
                "IPTV Kanalları".equals(L10n.tForLang(L10n.LANG_TR, "iptv_virtual_app_name"))
                        && "IPTV Channels".equals(L10n.tForLang(L10n.LANG_EN, "iptv_virtual_app_name"))
                        && "IPTV-Kanäle".equals(L10n.tForLang(L10n.LANG_DE, "iptv_virtual_app_name")));

        String trHtml = CompanionWebServer.buildWebUiHtmlForLang(L10n.LANG_TR);
        String enHtml = CompanionWebServer.buildWebUiHtmlForLang(L10n.LANG_EN);
        check("web studio IPTV section present & XSS-safe",
                trHtml.contains("/api/iptv/config") && enHtml.contains("/api/iptv/status")
                        && !trHtml.contains("innerHTML") && !enHtml.contains("innerHTML")
                        && !trHtml.contains("?pin=") && !enHtml.contains("?pin="));
    }

    private static void testIptvStreamHelperAndExoPlayerDeps() {
        // User-Agent profiles & per-channel override
        check("ua default VLC",
                IptvStreamHelper.USER_AGENT_VLC.equals(IptvStreamHelper.resolveUserAgent("", IptvStreamHelper.UA_VLC)));
        check("ua channel override wins",
                "CustomPanelUA/2.0".equals(IptvStreamHelper.resolveUserAgent("CustomPanelUA/2.0", IptvStreamHelper.UA_VLC)));
        check("ua smarters profile",
                IptvStreamHelper.USER_AGENT_SMARTERS.equals(IptvStreamHelper.resolveUserAgent(null, IptvStreamHelper.UA_SMARTERS)));
        check("ua chrome tv profile",
                IptvStreamHelper.USER_AGENT_CHROME_TV.equals(IptvStreamHelper.resolveUserAgent("   ", IptvStreamHelper.UA_CHROME_TV)));
        check("ua lavf profile",
                IptvStreamHelper.USER_AGENT_LAVF.equals(IptvStreamHelper.resolveUserAgent("", IptvStreamHelper.UA_LAVF)));

        // Stream format detection
        check("fmt detect hls .m3u8",
                IptvStreamHelper.detectStreamFormat("http://panel.example.com:8080/live/u/p/123.m3u8") == IptvStreamHelper.FORMAT_HLS);
        check("fmt detect ts .ts",
                IptvStreamHelper.detectStreamFormat("http://panel.example.com:8080/live/u/p/123.ts") == IptvStreamHelper.FORMAT_TS);
        check("fmt detect dash .mpd",
                IptvStreamHelper.detectStreamFormat("https://cdn.example.com/live/manifest.mpd") == IptvStreamHelper.FORMAT_DASH);
        check("fmt detect extensionless xtream /live/u/p/456 -> TS",
                IptvStreamHelper.detectStreamFormat("http://panel.example.com:8080/live/user/pass/456") == IptvStreamHelper.FORMAT_TS);
        check("fmt detect short extensionless xtream /u/p/789 -> TS",
                IptvStreamHelper.detectStreamFormat("http://panel.example.com:8080/user/pass/789") == IptvStreamHelper.FORMAT_TS);
        check("fmt detect query output=ts",
                IptvStreamHelper.detectStreamFormat("http://panel.example.com/play.php?id=1&output=ts") == IptvStreamHelper.FORMAT_TS);
        check("fmt detect query output=hls",
                IptvStreamHelper.detectStreamFormat("http://panel.example.com/play.php?id=1&output=hls") == IptvStreamHelper.FORMAT_HLS);
        check("fmt badge labels",
                "HLS".equals(IptvStreamHelper.formatBadgeLabel("http://a.com/1.m3u8"))
                        && "TS".equals(IptvStreamHelper.formatBadgeLabel("http://a.com/1.ts"))
                        && "DASH".equals(IptvStreamHelper.formatBadgeLabel("http://a.com/1.mpd"))
                        && "LIVE".equals(IptvStreamHelper.formatBadgeLabel("http://a.com/stream.php")));

        // Alternate format fallback URL derivation
        check("alt url m3u8 -> ts",
                "http://panel.example.com:8080/live/u/p/123.ts"
                        .equals(IptvStreamHelper.buildAlternateFormatUrl("http://panel.example.com:8080/live/u/p/123.m3u8")));
        check("alt url ts -> m3u8",
                "http://panel.example.com:8080/live/u/p/123.m3u8"
                        .equals(IptvStreamHelper.buildAlternateFormatUrl("http://panel.example.com:8080/live/u/p/123.ts")));
        check("alt url extensionless xtream -> .m3u8",
                "http://panel.example.com:8080/live/u/p/123.m3u8"
                        .equals(IptvStreamHelper.buildAlternateFormatUrl("http://panel.example.com:8080/live/u/p/123")));
        check("alt url query output=ts -> output=m3u8",
                "http://panel.example.com/get.php?id=1&output=m3u8"
                        .equals(IptvStreamHelper.buildAlternateFormatUrl("http://panel.example.com/get.php?id=1&output=ts")));
        check("alt url query output=m3u8 -> output=ts",
                "http://panel.example.com/get.php?id=1&output=ts"
                        .equals(IptvStreamHelper.buildAlternateFormatUrl("http://panel.example.com/get.php?id=1&output=m3u8")));
        check("alt url rejects file://",
                IptvStreamHelper.buildAlternateFormatUrl("file:///etc/passwd.m3u8") == null);

        // External headers array
        String[] both = IptvStreamHelper.buildExternalHeadersArray("VLC/3.0", "https://ref.example.com");
        check("ext headers ua+ref length == 4",
                both.length == 4 && "User-Agent".equals(both[0]) && "VLC/3.0".equals(both[1])
                        && "Referer".equals(both[2]) && "https://ref.example.com".equals(both[3]));
        String[] uaOnly = IptvStreamHelper.buildExternalHeadersArray("VLC/3.0", "");
        check("ext headers ua only length == 2", uaOnly.length == 2 && "User-Agent".equals(uaOnly[0]));

        // Localized diagnostics
        String d403 = IptvStreamHelper.buildDiagnosticMessage(L10n.LANG_TR, 403, false, false, false, false, "");
        check("diag HTTP 403 contains status", d403.contains("HTTP 403"));
        String d404 = IptvStreamHelper.buildDiagnosticMessage(L10n.LANG_EN, 404, false, false, false, false, "");
        check("diag HTTP 404 contains status", d404.contains("HTTP 404"));
        String dCodec = IptvStreamHelper.buildDiagnosticMessage(L10n.LANG_DE, 0, false, true, false, false, "");
        check("diag codec non-empty", dCodec != null && !dCodec.isEmpty());

        // Verify pinned Media3 ExoPlayer 1.5.1 classes are present on runtime classpath
        String[] media3Classes = new String[] {
                "androidx.media3.exoplayer.ExoPlayer",
                "androidx.media3.exoplayer.DefaultRenderersFactory",
                "androidx.media3.exoplayer.DefaultLoadControl",
                "androidx.media3.exoplayer.hls.HlsMediaSource$Factory",
                "androidx.media3.exoplayer.dash.DashMediaSource$Factory",
                "androidx.media3.exoplayer.source.ProgressiveMediaSource$Factory",
                "androidx.media3.datasource.DefaultHttpDataSource$Factory",
                "androidx.media3.extractor.DefaultExtractorsFactory",
                "androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory"
        };
        for (String cls : media3Classes) {
            boolean loaded = false;
            try {
                Class.forName(cls, false, FtlUnitTests.class.getClassLoader());
                loaded = true;
            } catch (Throwable ignored) {}
            check("media3 class present: " + cls, loaded);
        }
    }

    private static void testGoogleTvLayoutAndCircleAspect() {
        check("HOME_LAYOUT_GOOGLE_TV constant == 3", UiPreferences.HOME_LAYOUT_GOOGLE_TV == 3);
        check("ASPECT_CIRCLE constant == 2", UiPreferences.ASPECT_CIRCLE == 2);

        check("greeting morning (8:00)",
                "gtv_greeting_morning".equals(GoogleTvHeroBuilder.getGreetingKeyForHour(8)));
        check("greeting afternoon (14:00)",
                "gtv_greeting_afternoon".equals(GoogleTvHeroBuilder.getGreetingKeyForHour(14)));
        check("greeting evening (19:00)",
                "gtv_greeting_evening".equals(GoogleTvHeroBuilder.getGreetingKeyForHour(19)));
        check("greeting night (23:00)",
                "gtv_greeting_night".equals(GoogleTvHeroBuilder.getGreetingKeyForHour(23)));
        check("greeting night (2:00)",
                "gtv_greeting_night".equals(GoogleTvHeroBuilder.getGreetingKeyForHour(2)));

        check("layout_google_tv localized",
                "Google TV".equals(L10n.tForLang(L10n.LANG_TR, "layout_google_tv"))
                        && "Google TV".equals(L10n.tForLang(L10n.LANG_EN, "layout_google_tv"))
                        && "Google TV".equals(L10n.tForLang(L10n.LANG_DE, "layout_google_tv")));
        check("aspect_circle localized",
                "Daire (Google TV)".equals(L10n.tForLang(L10n.LANG_TR, "aspect_circle"))
                        && "Circle (Google TV)".equals(L10n.tForLang(L10n.LANG_EN, "aspect_circle"))
                        && "Kreis (Google TV)".equals(L10n.tForLang(L10n.LANG_DE, "aspect_circle")));
        check("nav tabs localized TR/EN/DE",
                "Canlı TV".equals(L10n.tForLang(L10n.LANG_TR, "nav_live_tv"))
                        && "Live".equals(L10n.tForLang(L10n.LANG_EN, "nav_live_tv"))
                        && "Live-TV".equals(L10n.tForLang(L10n.LANG_DE, "nav_live_tv")));

        testDesignOverhaulAndMotionHygiene();
    }

    private static void testDesignOverhaulAndMotionHygiene() {
        // 1. DesignTokens & balanced 4x2 wallpaper gallery
        check("DesignTokens focus duration <= 160ms", DesignTokens.DUR_FOCUS_MS > 0 && DesignTokens.DUR_FOCUS_MS <= 160L);
        check("DesignTokens overlay duration <= 220ms", DesignTokens.DUR_OVERLAY_MS > 0 && DesignTokens.DUR_OVERLAY_MS <= 220L);
        check("DesignTokens scaledDuration(null, null, 130) == 130",
                DesignTokens.scaledDuration(null, null, DesignTokens.DUR_FOCUS_MS) == DesignTokens.DUR_FOCUS_MS);
        check("DesignTokens scaledDuration(null, null, 0) == 0",
                DesignTokens.scaledDuration(null, null, 0L) == 0L);
        check("Wallpaper gallery has even 4x2 count (8 themes)",
                WallpaperManagerHelper.WALLPAPER_RES.length == 8
                        && WallpaperManagerHelper.SOLID_THEMES.length == 8);

        // 2. Weather min/max reconciliation & stale date rollover
        float[] b1 = WeatherWidgetHelper.reconcileDailyBounds(3f, 5f, 18f);
        check("weather bounds expand min when current < min", b1[0] == 3f && b1[1] == 18f);
        float[] b2 = WeatherWidgetHelper.reconcileDailyBounds(25f, 10f, 22f);
        check("weather bounds expand max when current > max", b2[0] == 10f && b2[1] == 25f);
        check("weather date stale when yesterday != today",
                WeatherWidgetHelper.isForecastDateStale("2026-12-25", "2026-12-26"));
        check("weather date fresh when equal",
                !WeatherWidgetHelper.isForecastDateStale("2026-12-26", "2026-12-26"));
        check("weather date non-stale when empty",
                !WeatherWidgetHelper.isForecastDateStale("", "2026-12-26"));

        // 3. Cleaned L10n terminology (no mixed language / jargon)
        check("ott_channels TR cleaned", "Canlı TV & Yayınlar".equals(L10n.tForLang(L10n.LANG_TR, "ott_channels")));
        check("ott_channels EN cleaned", "Live TV & Streams".equals(L10n.tForLang(L10n.LANG_EN, "ott_channels")));
        check("layout_clean TR cleaned", "Temiz Düzen".equals(L10n.tForLang(L10n.LANG_TR, "layout_clean")));
        check("language TR/EN/DE single-language",
                "Dil".equals(L10n.tForLang(L10n.LANG_TR, "language"))
                        && "Language".equals(L10n.tForLang(L10n.LANG_EN, "language"))
                        && "Sprache".equals(L10n.tForLang(L10n.LANG_DE, "language")));
        check("no_hidden_apps_short localized",
                "Yok".equals(L10n.tForLang(L10n.LANG_TR, "no_hidden_apps_short"))
                        && "None".equals(L10n.tForLang(L10n.LANG_EN, "no_hidden_apps_short"))
                        && "Keine".equals(L10n.tForLang(L10n.LANG_DE, "no_hidden_apps_short")));
        check("web_rename_btn TR cleaned", "Adlandır".equals(L10n.tForLang(L10n.LANG_TR, "web_rename_btn")));
        check("wp_midnight_slate localized",
                "Gece Arduvazı".equals(L10n.tForLang(L10n.LANG_TR, "wp_midnight_slate"))
                        && "Midnight Slate".equals(L10n.tForLang(L10n.LANG_EN, "wp_midnight_slate")));

        // 4. Companion Web Studio HTML craft & motion hygiene
        String htmlTr = CompanionWebServer.buildWebUiHtmlForLang(L10n.LANG_TR);
        check("web html no transition:all", !htmlTr.contains("transition:all"));
        check("web html has prefers-reduced-motion", htmlTr.contains("prefers-reduced-motion:reduce"));
        check("web html hides HLS/TS row in default M3U mode", htmlTr.contains("id='iptvFmtRow' class='seg hid'"));
        check("web html fixes PIN placeholder spacing via :not(:placeholder-shown)",
                htmlTr.contains(".pin-in:not(:placeholder-shown)"));
        check("web html uses SVG star icons (no Unicode star)",
                htmlTr.contains("createElementNS(ns,'svg')") && !htmlTr.contains("'★'"));
        check("web html remains XSS-safe (no innerHTML, no ?pin=)",
                !htmlTr.contains("innerHTML") && !htmlTr.contains("?pin="));

        // 5. v15.2 Automatic release check & in-app update notification logic
        long baseNow = 1_760_000_000_000L;
        check("auto-check triggers on first run (last == 0)", UpdateChecker.shouldAutoCheck(0L, baseNow));
        check("auto-check throttled within 6h",
                !UpdateChecker.shouldAutoCheck(baseNow - (2L * 60L * 60L * 1000L), baseNow));
        check("auto-check triggers after 6h",
                UpdateChecker.shouldAutoCheck(baseNow - UpdateChecker.AUTO_CHECK_INTERVAL_MS, baseNow));
        check("auto-check triggers if clock jumped backwards",
                UpdateChecker.shouldAutoCheck(baseNow + 10_000L, baseNow));

        UpdateChecker.CheckResult otaAvail = new UpdateChecker.CheckResult(
                UpdateChecker.Status.UPDATE_AVAILABLE,
                "15.1", "15.2", "v15.2", "Auto update",
                "https://github.com/dursuntokgoz/Fast-TV-Launcher/releases/tag/v15.2",
                "Fast-TV-Launcher-v15.2.apk",
                "https://github.com/dursuntokgoz/Fast-TV-Launcher/releases/download/v15.2/Fast-TV-Launcher-v15.2.apk",
                3_600_000L,
                "https://github.com/dursuntokgoz/Fast-TV-Launcher/releases/download/v15.2/SHA256SUMS.txt",
                "2026-12-26T12:00:00Z");
        check("shouldNotifyUpdate true when not dismissed",
                UpdateChecker.shouldNotifyUpdate(otaAvail, ""));
        check("shouldNotifyUpdate false when same version dismissed",
                !UpdateChecker.shouldNotifyUpdate(otaAvail, "15.2"));
        check("shouldNotifyUpdate false when same version dismissed with v prefix",
                !UpdateChecker.shouldNotifyUpdate(otaAvail, "v15.2"));
        check("shouldNotifyUpdate true when older version was dismissed",
                UpdateChecker.shouldNotifyUpdate(otaAvail, "15.1"));
        check("update_now localized TR/EN/DE",
                "Şimdi Güncelle".equals(L10n.tForLang(L10n.LANG_TR, "update_now"))
                        && "Update Now".equals(L10n.tForLang(L10n.LANG_EN, "update_now"))
                        && "Jetzt aktualisieren".equals(L10n.tForLang(L10n.LANG_DE, "update_now")));
    }
}
