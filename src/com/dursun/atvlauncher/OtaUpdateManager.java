package com.dursun.atvlauncher;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.Socket;
import java.net.URI;
import java.net.URL;
import java.net.UnknownHostException;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLSocketFactory;

/**
 * Zero-dependency In-App OTA APK Downloader, SHA-256 Verifier, and Package Installer launcher.
 *
 * Security invariants:
 * - Zero background polling; runs strictly on explicit user action.
 * - Enforces HTTPS/443 + host allowlist (github.com, objects.githubusercontent.com,
 *   release-assets.githubusercontent.com) on the initial URL and EVERY redirect hop (max 5).
 * - Downloads SHA256SUMS.txt (capped at 64 KB) and APK (capped at 64 MB) to a .tmp file.
 * - Flushes & fsyncs the .tmp file, computes SHA-256 from disk, and compares in constant time.
 * - Verifies PackageManager archive packageName matches this app before atomic rename.
 * - Launches Android's PackageInstaller via read-only OtaApkFileProvider + FLAG_GRANT_READ_URI_PERMISSION.
 * - Deletes temp files immediately on cancellation, error, or checksum mismatch.
 */
public final class OtaUpdateManager {

    static final int MAX_REDIRECTS = 5;
    static final int MAX_SHA256SUMS_BYTES = 64 * 1024;
    static final long MAX_APK_BYTES = 64L * 1024L * 1024L;
    private static final int CONNECT_TIMEOUT_MS = 10000;
    private static final int READ_TIMEOUT_MS = 20000;
    private static final long PROGRESS_THROTTLE_MS = 120L;
    private static final long PROGRESS_THROTTLE_BYTES = 64L * 1024L;
    private static final long STALE_APK_TTL_MS = 30L * 60L * 1000L;

    private static final ThreadFactory DAEMON_FACTORY = new ThreadFactory() {
        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "FTL-OTA");
            t.setDaemon(true);
            return t;
        }
    };
    private static final ExecutorService DOWNLOAD_EXECUTOR = Executors.newSingleThreadExecutor(DAEMON_FACTORY);
    private static final ExecutorService CANCEL_EXECUTOR = Executors.newCachedThreadPool(DAEMON_FACTORY);

    public enum Phase {
        FETCHING_CHECKSUM,
        DOWNLOADING_APK,
        VERIFYING_SHA256,
        READY_TO_INSTALL
    }

    public enum ErrorCode {
        CANCELLED,
        INVALID_URL,
        REDIRECT_BLOCKED,
        NETWORK_ERROR,
        FILE_TOO_LARGE,
        CHECKSUM_MISSING,
        CHECKSUM_MISMATCH,
        INVALID_PACKAGE,
        IO_ERROR
    }

    public interface DownloadListener {
        void onProgress(Phase phase, long downloadedBytes, long totalBytes);
        void onVerified(File verifiedApk, String sha256Hex);
        void onError(ErrorCode errorCode, String detail);
    }

    interface UrlValidator {
        boolean isAllowed(String url);
    }

    interface PackageArchiveVerifier {
        boolean isExpectedPackage(File apkFile);
    }

    static final UrlValidator STRICT_GITHUB_VALIDATOR = new UrlValidator() {
        @Override
        public boolean isAllowed(String url) {
            return UpdateChecker.isAllowedReleaseLinkUrl(url);
        }
    };

    public static final class DownloadHandle {
        private final AtomicBoolean cancelled = new AtomicBoolean(false);
        private volatile HttpURLConnection activeConnection;
        private volatile Socket activeSocket;

        void setActiveConnection(HttpURLConnection conn) {
            this.activeConnection = conn;
            if (cancelled.get() && conn != null) {
                disconnectAsync(conn);
            }
        }

        void setActiveSocket(Socket sock) {
            this.activeSocket = sock;
            if (cancelled.get() && sock != null) {
                closeSocketAsync(sock);
            }
        }

        public boolean isCancelled() {
            return cancelled.get();
        }

        public void cancel() {
            if (cancelled.compareAndSet(false, true)) {
                Socket sock = activeSocket;
                if (sock != null) {
                    closeSocketAsync(sock);
                }
                HttpURLConnection conn = activeConnection;
                if (conn != null) {
                    disconnectAsync(conn);
                }
            }
        }

        private static void closeSocketAsync(final Socket sock) {
            CANCEL_EXECUTOR.execute(new Runnable() {
                @Override
                public void run() {
                    try {
                        sock.close();
                    } catch (Throwable ignored) {}
                }
            });
        }

        private static void disconnectAsync(final HttpURLConnection conn) {
            CANCEL_EXECUTOR.execute(new Runnable() {
                @Override
                public void run() {
                    try {
                        conn.disconnect();
                    } catch (Throwable ignored) {}
                }
            });
        }
    }

    /**
     * Zero-reflection SSLSocketFactory delegate that records the raw Socket on DownloadHandle
     * while returning the exact unwrapped SSLSocket so Conscrypt SNI/ALPN/hostname checks remain intact.
     */
    static final class TrackingSSLSocketFactory extends SSLSocketFactory {
        private final SSLSocketFactory delegate;
        private final DownloadHandle handle;

        TrackingSSLSocketFactory(SSLSocketFactory delegate, DownloadHandle handle) {
            this.delegate = delegate;
            this.handle = handle;
        }

        private Socket track(Socket sock) throws IOException {
            if (handle != null) {
                handle.setActiveSocket(sock);
                if (handle.isCancelled()) {
                    try { sock.close(); } catch (Throwable ignored) {}
                    throw new IOException("cancelled");
                }
            }
            return sock;
        }

        @Override
        public String[] getDefaultCipherSuites() {
            return delegate.getDefaultCipherSuites();
        }

        @Override
        public String[] getSupportedCipherSuites() {
            return delegate.getSupportedCipherSuites();
        }

        @Override
        public Socket createSocket() throws IOException {
            return track(delegate.createSocket());
        }

        @Override
        public Socket createSocket(Socket s, String host, int port, boolean autoClose) throws IOException {
            return track(delegate.createSocket(s, host, port, autoClose));
        }

        @Override
        public Socket createSocket(String host, int port) throws IOException, UnknownHostException {
            return track(delegate.createSocket(host, port));
        }

        @Override
        public Socket createSocket(String host, int port, InetAddress localHost, int localPort)
                throws IOException, UnknownHostException {
            return track(delegate.createSocket(host, port, localHost, localPort));
        }

        @Override
        public Socket createSocket(InetAddress host, int port) throws IOException {
            return track(delegate.createSocket(host, port));
        }

        @Override
        public Socket createSocket(InetAddress address, int port, InetAddress localAddress, int localPort)
                throws IOException {
            return track(delegate.createSocket(address, port, localAddress, localPort));
        }
    }

    private static final class TextFetchResult {
        final String text;
        final ErrorCode errorCode;

        TextFetchResult(String text, ErrorCode errorCode) {
            this.text = text;
            this.errorCode = errorCode;
        }
    }

    static final class OtaPipelineResult {
        final boolean success;
        final File verifiedApk;
        final String sha256Hex;
        final ErrorCode errorCode;
        final String detail;

        private OtaPipelineResult(boolean success, File verifiedApk, String sha256Hex,
                ErrorCode errorCode, String detail) {
            this.success = success;
            this.verifiedApk = verifiedApk;
            this.sha256Hex = sha256Hex != null ? sha256Hex : "";
            this.errorCode = errorCode;
            this.detail = detail != null ? detail : "";
        }

        static OtaPipelineResult ok(File file, String sha256Hex) {
            return new OtaPipelineResult(true, file, sha256Hex, null, "");
        }

        static OtaPipelineResult fail(ErrorCode code, String detail) {
            return new OtaPipelineResult(false, null, "", code, detail);
        }
    }

    private static final class RedirectException extends IOException {
        private static final long serialVersionUID = 1L;

        RedirectException(String msg) {
            super(msg);
        }
    }

    private OtaUpdateManager() {}

    public static DownloadHandle startDownloadAndVerify(
            Context ctx,
            final UpdateChecker.CheckResult release,
            final DownloadListener listener) {
        final DownloadHandle handle = new DownloadHandle();
        if (ctx == null || release == null || listener == null) {
            return handle;
        }
        final Context appCtx = ctx.getApplicationContext();
        final String userAgent = "FastTVLauncher/" + UpdateChecker.getCurrentVersionName(appCtx);
        final File otaDir = OtaApkFileProvider.getOtaDir(appCtx);
        final Handler mainHandler = new Handler(Looper.getMainLooper());

        final DownloadListener mainListener = new DownloadListener() {
            @Override
            public void onProgress(final Phase phase, final long downloadedBytes, final long totalBytes) {
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        listener.onProgress(phase, downloadedBytes, totalBytes);
                    }
                });
            }

            @Override
            public void onVerified(final File verifiedApk, final String sha256Hex) {
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        listener.onVerified(verifiedApk, sha256Hex);
                    }
                });
            }

            @Override
            public void onError(final ErrorCode errorCode, final String detail) {
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        listener.onError(errorCode, detail);
                    }
                });
            }
        };

        final PackageArchiveVerifier pkgVerifier = new PackageArchiveVerifier() {
            @Override
            public boolean isExpectedPackage(File apkFile) {
                return verifyApkArchivePackageName(appCtx, apkFile);
            }
        };

        DOWNLOAD_EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                OtaPipelineResult res = executeDownloadAndVerifySync(
                        otaDir,
                        release.apkName,
                        release.apkUrl,
                        release.apkSizeBytes,
                        release.sha256SumsUrl,
                        userAgent,
                        MAX_APK_BYTES,
                        STRICT_GITHUB_VALIDATOR,
                        pkgVerifier,
                        handle,
                        mainListener);
                if (res.success) {
                    mainListener.onVerified(res.verifiedApk, res.sha256Hex);
                } else {
                    mainListener.onError(res.errorCode, res.detail);
                }
            }
        });
        return handle;
    }

    static OtaPipelineResult executeDownloadAndVerifySync(
            File otaDir,
            String apkName,
            String apkUrl,
            long expectedApkSizeBytes,
            String sha256SumsUrl,
            String userAgent,
            long maxApkBytes,
            UrlValidator validator,
            PackageArchiveVerifier pkgVerifier,
            DownloadHandle handle,
            DownloadListener progressListener) {

        if (handle != null && handle.isCancelled()) {
            return OtaPipelineResult.fail(ErrorCode.CANCELLED, "");
        }
        if (otaDir == null || apkName == null || apkName.trim().isEmpty()
                || apkUrl == null || sha256SumsUrl == null || validator == null) {
            return OtaPipelineResult.fail(ErrorCode.INVALID_URL, "");
        }
        if (!validator.isAllowed(apkUrl) || !validator.isAllowed(sha256SumsUrl)) {
            return OtaPipelineResult.fail(ErrorCode.INVALID_URL, "");
        }

        if (!otaDir.exists() && !otaDir.mkdirs()) {
            return OtaPipelineResult.fail(ErrorCode.IO_ERROR, "ota dir");
        }

        File tmpFile = new File(otaDir, OtaApkFileProvider.OTA_APK_FILENAME + ".tmp");
        File finalApk = new File(otaDir, OtaApkFileProvider.OTA_APK_FILENAME);
        deleteQuietly(tmpFile);
        deleteQuietly(finalApk);
        boolean promoted = false;

        try {
            // Phase 1: Download & parse SHA256SUMS.txt
            if (progressListener != null) {
                progressListener.onProgress(Phase.FETCHING_CHECKSUM, 0L, 0L);
            }
            TextFetchResult sumsFetch = downloadSmallTextWithRedirects(
                    sha256SumsUrl, MAX_SHA256SUMS_BYTES, userAgent, validator, handle);
            if (handle != null && handle.isCancelled()) {
                return OtaPipelineResult.fail(ErrorCode.CANCELLED, "");
            }
            if (sumsFetch.errorCode != null) {
                return OtaPipelineResult.fail(sumsFetch.errorCode, "");
            }
            if (sumsFetch.text == null) {
                return OtaPipelineResult.fail(ErrorCode.CHECKSUM_MISSING, "");
            }
            String expectedSha256 = parseExpectedSha256(sumsFetch.text, apkName);
            if (expectedSha256 == null) {
                return OtaPipelineResult.fail(ErrorCode.CHECKSUM_MISSING, apkName);
            }

            // Phase 2: Download APK over strict validated HTTPS redirects to .tmp file
            if (progressListener != null) {
                progressListener.onProgress(Phase.DOWNLOADING_APK, 0L, Math.max(0L, expectedApkSizeBytes));
            }
            ErrorCode dlErr = downloadFileWithRedirects(
                    apkUrl, tmpFile, expectedApkSizeBytes, maxApkBytes, userAgent,
                    validator, handle, progressListener);
            if (dlErr != null) {
                deleteQuietly(tmpFile);
                return OtaPipelineResult.fail(dlErr, "");
            }
            if (handle != null && handle.isCancelled()) {
                deleteQuietly(tmpFile);
                return OtaPipelineResult.fail(ErrorCode.CANCELLED, "");
            }

            // Phase 3: Compute SHA-256 of the synced .tmp file on disk and verify in constant time
            if (progressListener != null) {
                long len = tmpFile.length();
                progressListener.onProgress(Phase.VERIFYING_SHA256, len, len);
            }
            String actualSha256 = computeFileSha256Hex(tmpFile, handle);
            if (handle != null && handle.isCancelled()) {
                deleteQuietly(tmpFile);
                return OtaPipelineResult.fail(ErrorCode.CANCELLED, "");
            }
            if (!verifySha256HexConstantTime(expectedSha256, actualSha256)) {
                deleteQuietly(tmpFile);
                return OtaPipelineResult.fail(ErrorCode.CHECKSUM_MISMATCH, "");
            }

            // Phase 4: Verify downloaded APK archive belongs to our package and is not a downgrade
            if (pkgVerifier != null && !pkgVerifier.isExpectedPackage(tmpFile)) {
                deleteQuietly(tmpFile);
                return OtaPipelineResult.fail(ErrorCode.INVALID_PACKAGE, "");
            }
            if (handle != null && handle.isCancelled()) {
                deleteQuietly(tmpFile);
                return OtaPipelineResult.fail(ErrorCode.CANCELLED, "");
            }

            // Phase 5: Atomic promotion .tmp -> ftl-update.apk
            if (!tmpFile.renameTo(finalApk)) {
                deleteQuietly(finalApk);
                if (!tmpFile.renameTo(finalApk)) {
                    deleteQuietly(tmpFile);
                    return OtaPipelineResult.fail(ErrorCode.IO_ERROR, "rename");
                }
            }
            promoted = true;

            if (progressListener != null) {
                long len = finalApk.length();
                progressListener.onProgress(Phase.READY_TO_INSTALL, len, len);
            }
            return OtaPipelineResult.ok(finalApk, actualSha256);
        } catch (RedirectException re) {
            return OtaPipelineResult.fail(ErrorCode.REDIRECT_BLOCKED, re.getMessage());
        } catch (Exception e) {
            if (handle != null && handle.isCancelled()) {
                return OtaPipelineResult.fail(ErrorCode.CANCELLED, "");
            }
            return OtaPipelineResult.fail(ErrorCode.NETWORK_ERROR, "");
        } finally {
            if (!promoted) {
                deleteQuietly(tmpFile);
            }
            if (handle != null) {
                handle.setActiveSocket(null);
                handle.setActiveConnection(null);
            }
        }
    }

    private static HttpURLConnection openValidatedConnection(
            String startUrl,
            String userAgent,
            UrlValidator validator,
            DownloadHandle handle) throws IOException {

        String currentUrl = startUrl;
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            if (handle != null && handle.isCancelled()) {
                throw new IOException("cancelled");
            }
            if (!validator.isAllowed(currentUrl)) {
                throw new RedirectException("blocked host");
            }
            HttpURLConnection conn = (HttpURLConnection) new URL(currentUrl).openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setRequestProperty("User-Agent", userAgent);
            conn.setRequestProperty("Accept", "*/*");
            conn.setRequestProperty("Accept-Encoding", "identity");
            if (handle != null && conn instanceof HttpsURLConnection) {
                ((HttpsURLConnection) conn).setSSLSocketFactory(
                        new TrackingSSLSocketFactory(HttpsURLConnection.getDefaultSSLSocketFactory(), handle));
            }
            if (handle != null) {
                handle.setActiveConnection(conn);
            }

            int code;
            try {
                code = conn.getResponseCode();
            } catch (IOException ioe) {
                conn.disconnect();
                if (handle != null) {
                    handle.setActiveSocket(null);
                    handle.setActiveConnection(null);
                }
                throw ioe;
            }

            if (isRedirectStatus(code)) {
                String location = conn.getHeaderField("Location");
                conn.disconnect();
                if (handle != null) {
                    handle.setActiveSocket(null);
                    handle.setActiveConnection(null);
                }
                if (hop >= MAX_REDIRECTS) {
                    throw new RedirectException("too many redirects");
                }
                String nextUrl = resolveAndValidateRedirect(currentUrl, location, validator);
                if (nextUrl == null) {
                    throw new RedirectException("unsafe redirect");
                }
                currentUrl = nextUrl;
                continue;
            }
            return conn;
        }
        throw new RedirectException("too many redirects");
    }

    private static TextFetchResult downloadSmallTextWithRedirects(
            String url,
            int maxBytes,
            String userAgent,
            UrlValidator validator,
            DownloadHandle handle) throws IOException {

        HttpURLConnection conn = openValidatedConnection(url, userAgent, validator, handle);
        InputStream in = null;
        try {
            int code = conn.getResponseCode();
            if (code == 404) {
                return new TextFetchResult(null, ErrorCode.CHECKSUM_MISSING);
            }
            if (code != 200) {
                return new TextFetchResult(null, ErrorCode.NETWORK_ERROR);
            }
            long cl = conn.getContentLengthLong();
            if (cl > maxBytes) {
                return new TextFetchResult(null, ErrorCode.FILE_TOO_LARGE);
            }
            in = conn.getInputStream();
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int total = 0;
            int n;
            while ((n = in.read(buf)) != -1) {
                if (handle != null && handle.isCancelled()) {
                    return new TextFetchResult(null, ErrorCode.CANCELLED);
                }
                total += n;
                if (total > maxBytes) {
                    return new TextFetchResult(null, ErrorCode.FILE_TOO_LARGE);
                }
                baos.write(buf, 0, n);
            }
            return new TextFetchResult(new String(baos.toByteArray(), "UTF-8"), null);
        } finally {
            if (in != null) {
                try { in.close(); } catch (Exception ignored) {}
            }
            conn.disconnect();
            if (handle != null) {
                handle.setActiveSocket(null);
                handle.setActiveConnection(null);
            }
        }
    }

    private static ErrorCode downloadFileWithRedirects(
            String url,
            File destTmp,
            long expectedSizeBytes,
            long maxApkBytes,
            String userAgent,
            UrlValidator validator,
            DownloadHandle handle,
            DownloadListener progressListener) throws IOException {

        HttpURLConnection conn = openValidatedConnection(url, userAgent, validator, handle);
        InputStream in = null;
        FileOutputStream fos = null;
        try {
            if (conn.getResponseCode() != 200) {
                return ErrorCode.NETWORK_ERROR;
            }
            long contentLength = conn.getContentLengthLong();
            if (contentLength > maxApkBytes) {
                return ErrorCode.FILE_TOO_LARGE;
            }
            long totalHint = (contentLength > 0L) ? contentLength : Math.max(0L, expectedSizeBytes);

            in = conn.getInputStream();
            fos = new FileOutputStream(destTmp);
            byte[] buf = new byte[16384];
            long downloaded = 0L;
            long lastReportedBytes = 0L;
            long lastReportedMs = 0L;
            int n;
            while ((n = in.read(buf)) != -1) {
                if (handle != null && handle.isCancelled()) {
                    return ErrorCode.CANCELLED;
                }
                downloaded += n;
                if (downloaded > maxApkBytes) {
                    return ErrorCode.FILE_TOO_LARGE;
                }
                fos.write(buf, 0, n);

                if (progressListener != null) {
                    long nowMs = safeElapsedMs();
                    if ((downloaded - lastReportedBytes) >= PROGRESS_THROTTLE_BYTES
                            || (nowMs - lastReportedMs) >= PROGRESS_THROTTLE_MS) {
                        lastReportedBytes = downloaded;
                        lastReportedMs = nowMs;
                        progressListener.onProgress(Phase.DOWNLOADING_APK, downloaded, totalHint);
                    }
                }
            }
            if (downloaded <= 0L) {
                return ErrorCode.NETWORK_ERROR;
            }
            fos.flush();
            try { fos.getFD().sync(); } catch (Exception ignored) {}
            fos.close();
            fos = null;

            if (progressListener != null) {
                progressListener.onProgress(Phase.DOWNLOADING_APK, downloaded,
                        totalHint > 0L ? totalHint : downloaded);
            }
            return null;
        } finally {
            if (fos != null) {
                try { fos.close(); } catch (Exception ignored) {}
            }
            if (in != null) {
                try { in.close(); } catch (Exception ignored) {}
            }
            conn.disconnect();
            if (handle != null) {
                handle.setActiveSocket(null);
                handle.setActiveConnection(null);
            }
        }
    }

    private static long safeElapsedMs() {
        try {
            return SystemClock.elapsedRealtime();
        } catch (Throwable ignored) {
            return System.nanoTime() / 1000000L;
        }
    }

    static boolean isRedirectStatus(int code) {
        return code == 301 || code == 302 || code == 303 || code == 307 || code == 308;
    }

    static String resolveAndValidateRedirect(String currentUrl, String locationHeader) {
        return resolveAndValidateRedirect(currentUrl, locationHeader, STRICT_GITHUB_VALIDATOR);
    }

    static String resolveAndValidateRedirect(
            String currentUrl,
            String locationHeader,
            UrlValidator validator) {
        if (currentUrl == null || locationHeader == null || validator == null) return null;
        String loc = locationHeader.trim();
        if (loc.isEmpty()) return null;
        try {
            URI base = URI.create(currentUrl.trim());
            URI resolved = base.resolve(loc);
            String target = resolved.toString();
            return validator.isAllowed(target) ? target : null;
        } catch (Exception ignored) {
            return null;
        }
    }

    /**
     * Parses a standard sha256sum file (e.g. "<64-hex>  Fast-TV-Launcher-v12.3.apk")
     * and returns the lowercase 64-char SHA-256 hex digest matching apkFileName, or null.
     */
    static String parseExpectedSha256(String sumsText, String apkFileName) {
        if (sumsText == null || apkFileName == null) return null;
        String target = apkFileName.trim();
        if (target.isEmpty()) return null;

        String[] lines = sumsText.split("\\r?\\n");
        for (String rawLine : lines) {
            if (rawLine == null) continue;
            if (!rawLine.isEmpty() && rawLine.charAt(0) == '\uFEFF') {
                rawLine = rawLine.substring(1);
            }
            String line = rawLine.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;

            int ws = -1;
            for (int i = 0; i < line.length(); i++) {
                char c = line.charAt(i);
                if (c == ' ' || c == '\t') {
                    ws = i;
                    break;
                }
            }
            if (ws <= 0) continue;
            String hash = line.substring(0, ws).trim();
            String filePart = line.substring(ws).trim();
            if (filePart.startsWith("*")) {
                filePart = filePart.substring(1).trim();
            }
            if (filePart.startsWith("./")) {
                filePart = filePart.substring(2);
            }
            if (target.equals(filePart) && isValidSha256Hex(hash)) {
                return hash.toLowerCase(Locale.US);
            }
        }
        return null;
    }

    static boolean isValidSha256Hex(String hex) {
        if (hex == null || hex.length() != 64) return false;
        for (int i = 0; i < 64; i++) {
            char c = hex.charAt(i);
            boolean ok = (c >= '0' && c <= '9')
                    || (c >= 'a' && c <= 'f')
                    || (c >= 'A' && c <= 'F');
            if (!ok) return false;
        }
        return true;
    }

    static String computeFileSha256Hex(File file) throws Exception {
        return computeFileSha256Hex(file, null);
    }

    static String computeFileSha256Hex(File file, DownloadHandle handle) throws Exception {
        if (file == null || !file.isFile()) return "";
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        FileInputStream fis = null;
        try {
            fis = new FileInputStream(file);
            byte[] buf = new byte[16384];
            int n;
            while ((n = fis.read(buf)) != -1) {
                if (handle != null && handle.isCancelled()) {
                    return "";
                }
                md.update(buf, 0, n);
            }
        } finally {
            if (fis != null) {
                try { fis.close(); } catch (Exception ignored) {}
            }
        }
        return toHexLower(md.digest());
    }

    static boolean verifySha256HexConstantTime(String expectedHex, String actualHex) {
        if (!isValidSha256Hex(expectedHex) || !isValidSha256Hex(actualHex)) {
            return false;
        }
        try {
            byte[] a = expectedHex.toLowerCase(Locale.US).getBytes("UTF-8");
            byte[] b = actualHex.toLowerCase(Locale.US).getBytes("UTF-8");
            return MessageDigest.isEqual(a, b);
        } catch (Exception ignored) {
            return false;
        }
    }

    static int computePercent(long downloadedBytes, long totalBytes) {
        if (totalBytes <= 0L) return -1;
        if (downloadedBytes <= 0L) return 0;
        if (downloadedBytes >= totalBytes) return 100;
        return (int) Math.min(100L, (downloadedBytes * 100L) / totalBytes);
    }

    private static String toHexLower(byte[] bytes) {
        char[] hexChars = "0123456789abcdef".toCharArray();
        char[] out = new char[bytes.length * 2];
        for (int i = 0; i < bytes.length; i++) {
            int v = bytes[i] & 0xFF;
            out[i * 2] = hexChars[v >>> 4];
            out[i * 2 + 1] = hexChars[v & 0x0F];
        }
        return new String(out);
    }

    private static boolean verifyApkArchivePackageName(Context ctx, File apkFile) {
        if (ctx == null || apkFile == null || !apkFile.exists()) return false;
        try {
            PackageManager pm = ctx.getPackageManager();
            if (pm == null) return false;
            PackageInfo pi = pm.getPackageArchiveInfo(apkFile.getAbsolutePath(), 0);
            if (pi == null || !ctx.getPackageName().equals(pi.packageName)) {
                return false;
            }
            long currentCode = UpdateChecker.getCurrentVersionCode(ctx);
            long archiveCode = getArchiveVersionCode(pi);
            return archiveCode >= currentCode;
        } catch (Exception ignored) {
            return false;
        }
    }

    @SuppressWarnings("deprecation")
    private static long getArchiveVersionCode(PackageInfo pi) {
        if (pi == null) return -1L;
        if (Build.VERSION.SDK_INT >= 28) {
            return pi.getLongVersionCode();
        }
        return pi.versionCode;
    }

    public static boolean canInstallPackages(Context ctx) {
        if (ctx == null) return false;
        try {
            PackageManager pm = ctx.getPackageManager();
            return pm != null && pm.canRequestPackageInstalls();
        } catch (Exception ignored) {
            return false;
        }
    }

    public static boolean openUnknownSourcesSettings(Activity activity) {
        if (activity == null) return false;
        Intent perApp = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:" + activity.getPackageName()));
        if (tryStart(activity, perApp)) return true;

        Intent generic = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES);
        if (tryStart(activity, generic)) return true;

        Intent security = new Intent(Settings.ACTION_SECURITY_SETTINGS);
        if (tryStart(activity, security)) return true;

        return SystemStatusHelper.openSystemSettingsSafely(activity);
    }

    public static boolean launchPackageInstaller(Activity activity) {
        if (activity == null) return false;
        File apkFile = OtaApkFileProvider.getVerifiedApkFile(activity);
        if (!apkFile.exists() || !apkFile.isFile() || apkFile.length() <= 0L) {
            return false;
        }
        Uri apkUri = OtaApkFileProvider.getApkContentUri();

        Intent viewIntent = new Intent(Intent.ACTION_VIEW);
        viewIntent.setDataAndType(apkUri, OtaApkFileProvider.APK_MIME_TYPE);
        viewIntent.setClipData(ClipData.newRawUri("", apkUri));
        viewIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        if (tryStart(activity, viewIntent)) {
            return true;
        }

        @SuppressWarnings("deprecation")
        Intent installIntent = new Intent(Intent.ACTION_INSTALL_PACKAGE);
        installIntent.setData(apkUri);
        installIntent.setClipData(ClipData.newRawUri("", apkUri));
        installIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        installIntent.putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true);
        return tryStart(activity, installIntent);
    }

    private static boolean tryStart(Activity activity, Intent intent) {
        try {
            activity.startActivity(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException ignored) {
            return false;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    /**
     * Purges any leftover .tmp files unconditionally and removes stale or already-installed
     * verified OTA APK files from app cache. Safe to call off the main thread on cold launch.
     */
    public static void cleanupStaleFiles(Context ctx) {
        if (ctx == null) return;
        try {
            File dir = OtaApkFileProvider.getOtaDir(ctx);
            if (!dir.exists() || !dir.isDirectory()) return;
            File[] files = dir.listFiles();
            if (files == null) return;
            long now = System.currentTimeMillis();
            long currentCode = UpdateChecker.getCurrentVersionCode(ctx);
            PackageManager pm = ctx.getPackageManager();
            for (File f : files) {
                if (f == null || !f.isFile()) continue;
                String name = f.getName();
                if (name.endsWith(".tmp")) {
                    deleteQuietly(f);
                } else if (OtaApkFileProvider.OTA_APK_FILENAME.equals(name)) {
                    boolean stale = (now - f.lastModified()) > STALE_APK_TTL_MS;
                    boolean alreadyInstalled = false;
                    if (!stale && pm != null) {
                        try {
                            PackageInfo pi = pm.getPackageArchiveInfo(f.getAbsolutePath(), 0);
                            if (pi == null || !ctx.getPackageName().equals(pi.packageName)
                                    || getArchiveVersionCode(pi) <= currentCode) {
                                alreadyInstalled = true;
                            }
                        } catch (Exception ignored) {
                            alreadyInstalled = true;
                        }
                    }
                    if (stale || alreadyInstalled) {
                        deleteQuietly(f);
                    }
                } else {
                    deleteQuietly(f);
                }
            }
        } catch (Exception ignored) {}
    }

    public static void cleanupStaleFilesAsync(Context ctx) {
        if (ctx == null) return;
        final Context appCtx = ctx.getApplicationContext();
        DOWNLOAD_EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                cleanupStaleFiles(appCtx != null ? appCtx : ctx);
            }
        });
    }

    public static void deleteAllOtaFilesAsync(Context ctx) {
        if (ctx == null) return;
        final Context appCtx = ctx.getApplicationContext();
        DOWNLOAD_EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                deleteAllOtaFiles(appCtx != null ? appCtx : ctx);
            }
        });
    }

    public static void deleteAllOtaFiles(Context ctx) {
        if (ctx == null) return;
        try {
            File dir = OtaApkFileProvider.getOtaDir(ctx);
            if (!dir.exists() || !dir.isDirectory()) return;
            File[] files = dir.listFiles();
            if (files == null) return;
            for (File f : files) {
                deleteQuietly(f);
            }
        } catch (Exception ignored) {}
    }

    private static void deleteQuietly(File f) {
        if (f != null && f.exists()) {
            //noinspection ResultOfMethodCallIgnored
            f.delete();
        }
    }
}
