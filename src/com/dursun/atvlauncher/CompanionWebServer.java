package com.dursun.atvlauncher;

import android.content.Context;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

/**
 * On-demand, zero-dependency local LAN Web Studio server.
 * Starts ONLY when the user opens "Telefondan Yönet (Web)" and shuts down completely
 * when the dialog closes or after 15 minutes of inactivity (0 KB RAM / 0% CPU when off).
 * Protected by a cryptographically random per-session 4-digit PIN (X-Pin header only),
 * per-IP brute-force lockout, RFC1918/loopback IP + Host validation, and upload/input guards.
 */
public final class CompanionWebServer {

    public interface WebCallbacks {
        Map<String, AppItem> getAppsSnapshot();
        void onDataMutatedFromWeb();
        void onWallpaperMutatedFromWeb();
        void onIdleTimeoutFromWeb();
    }

    private static final int BASE_PORT = 8787;
    static final int MAX_UPLOAD_BYTES = 8 * 1024 * 1024; // 8 MB safety cap
    private static final int MAX_HEADER_COUNT = 32;
    private static final int MAX_HEADER_BYTES = 8192;
    private static final int MAX_IMAGE_DIM = 4096;
    private static final int MAX_FAILED_PIN_ATTEMPTS = 5;
    private static final long PIN_LOCKOUT_MS = 60L * 1000L;
    private static final long IDLE_TIMEOUT_MS = 15L * 60L * 1000L;
    private static final int MAX_TRACKED_IPS = 64;
    private static final Pattern PKG_PATTERN =
            Pattern.compile("^[a-zA-Z0-9_]+(\\.[a-zA-Z0-9_]+)+$");

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private static final class PinAttemptState {
        int failedCount;
        long lockedUntilMs;
    }

    private final Context appCtx;
    private final AppRepository repository;
    private final UiPreferences uiPrefs;
    private final TileCustomizationStore customStore;
    private final WebCallbacks callbacks;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ConcurrentHashMap<String, PinAttemptState> pinAttempts = new ConcurrentHashMap<>();

    private ServerSocket serverSocket;
    private ExecutorService acceptExecutor;
    private ExecutorService workerExecutor;
    private volatile boolean running = false;
    private int boundPort = BASE_PORT;
    private String sessionPin = "0000";

    private final Runnable idleShutdownTask = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            stop();
            if (callbacks != null) {
                callbacks.onIdleTimeoutFromWeb();
            }
        }
    };

    public CompanionWebServer(
            Context ctx,
            AppRepository repository,
            UiPreferences uiPrefs,
            TileCustomizationStore customStore,
            WebCallbacks callbacks) {
        this.appCtx = ctx.getApplicationContext();
        this.repository = repository;
        this.uiPrefs = uiPrefs;
        this.customStore = customStore;
        this.callbacks = callbacks;
    }

    public String startAndGetUrl() {
        stop();
        pinAttempts.clear();
        sessionPin = String.format(Locale.US, "%04d", 1000 + SECURE_RANDOM.nextInt(9000));
        for (int p = BASE_PORT; p < BASE_PORT + 10; p++) {
            try {
                serverSocket = new ServerSocket(p);
                boundPort = p;
                break;
            } catch (Exception ignored) {
                serverSocket = null;
            }
        }
        if (serverSocket == null) return null;

        running = true;
        resetIdleTimer();
        workerExecutor = Executors.newFixedThreadPool(3);
        acceptExecutor = Executors.newSingleThreadExecutor();
        acceptExecutor.execute(new Runnable() {
            @Override
            public void run() {
                while (running && serverSocket != null && !serverSocket.isClosed()) {
                    try {
                        final Socket client = serverSocket.accept();
                        if (!isAllowedClientAddress(client.getInetAddress())) {
                            try { client.close(); } catch (Exception ignored) {}
                            continue;
                        }
                        ExecutorService workers = workerExecutor;
                        if (workers == null || workers.isShutdown()) {
                            try { client.close(); } catch (Exception ignored) {}
                            continue;
                        }
                        workers.execute(new Runnable() {
                            @Override
                            public void run() {
                                try {
                                    client.setSoTimeout(8000);
                                    handleClient(client);
                                } catch (Exception ignored) {
                                } finally {
                                    try { client.close(); } catch (Exception ignored) {}
                                }
                            }
                        });
                    } catch (Exception ignored) {
                    }
                }
            }
        });

        String ip = resolveLocalIpv4();
        return "http://" + ip + ":" + boundPort;
    }

    private void resetIdleTimer() {
        mainHandler.removeCallbacks(idleShutdownTask);
        if (running) {
            mainHandler.postDelayed(idleShutdownTask, IDLE_TIMEOUT_MS);
        }
    }

    public String getSessionPin() {
        return sessionPin;
    }

    public int getBoundPort() {
        return boundPort;
    }

    public void stop() {
        running = false;
        mainHandler.removeCallbacks(idleShutdownTask);
        if (serverSocket != null) {
            try { serverSocket.close(); } catch (Exception ignored) {}
            serverSocket = null;
        }
        if (acceptExecutor != null) {
            try { acceptExecutor.shutdownNow(); } catch (Exception ignored) {}
            acceptExecutor = null;
        }
        if (workerExecutor != null) {
            try { workerExecutor.shutdownNow(); } catch (Exception ignored) {}
            workerExecutor = null;
        }
        pinAttempts.clear();
    }

    private void handleClient(Socket socket) throws Exception {
        BufferedInputStream in = new BufferedInputStream(socket.getInputStream());
        OutputStream out = socket.getOutputStream();
        String clientIp = (socket.getInetAddress() != null)
                ? socket.getInetAddress().getHostAddress() : "unknown";

        String requestLine = readLine(in);
        if (requestLine == null || requestLine.isEmpty()) return;
        String[] parts = requestLine.split(" ");
        if (parts.length < 2) return;
        String method = parts[0].toUpperCase(Locale.US);
        String rawTarget = parts[1];

        String path = rawTarget;
        Map<String, String> query = new HashMap<>();
        int qIdx = rawTarget.indexOf('?');
        if (qIdx >= 0) {
            path = rawTarget.substring(0, qIdx);
            parseQuery(rawTarget.substring(qIdx + 1), query);
        }

        Map<String, String> headers = new HashMap<>();
        int contentLength = 0;
        boolean invalidContentLength = false;
        int headerCount = 0;
        int totalHeaderBytes = requestLine.length();
        String line;
        while ((line = readLine(in)) != null && !line.isEmpty()) {
            headerCount++;
            totalHeaderBytes += line.length() + 2;
            if (headerCount > MAX_HEADER_COUNT || totalHeaderBytes > MAX_HEADER_BYTES) {
                sendJson(out, 400, "{\"ok\":false,\"error\":\"Headers too large\"}");
                return;
            }
            int colon = line.indexOf(':');
            if (colon > 0) {
                String k = line.substring(0, colon).trim().toLowerCase(Locale.US);
                String v = line.substring(colon + 1).trim();
                headers.put(k, v);
                if ("content-length".equals(k)) {
                    try {
                        long cl = Long.parseLong(v);
                        if (cl < 0) {
                            invalidContentLength = true;
                        } else if (cl > MAX_UPLOAD_BYTES) {
                            sendJson(out, 413, "{\"ok\":false,\"error\":\"Payload too large\"}");
                            return;
                        } else {
                            contentLength = (int) cl;
                        }
                    } catch (Exception e) {
                        invalidContentLength = true;
                    }
                }
            }
        }
        if (invalidContentLength) {
            sendJson(out, 400, "{\"ok\":false,\"error\":\"Invalid Content-Length\"}");
            return;
        }

        // Prevent DNS rebinding by validating Host header against loopback / local IP
        String hostHeader = headers.get("host");
        if (hostHeader != null && !isAllowedHostHeader(hostHeader)) {
            sendJson(out, 403, "{\"ok\":false,\"error\":\"Forbidden host\"}");
            return;
        }

        if ("GET".equals(method) && ("/".equals(path) || "/index.html".equals(path))) {
            resetIdleTimer();
            String html = buildWebUiHtmlForLang(L10n.resolveEffectiveLang(uiPrefs));
            sendResponse(out, 200, "text/html; charset=utf-8", html.getBytes("UTF-8"), null);
            return;
        }

        // Enforce per-IP brute-force lockout before checking PIN
        long nowMs = SystemClock.elapsedRealtime();
        if (isIpLockedOut(clientIp, nowMs)) {
            sendJson(out, 429, "{\"ok\":false,\"error\":\"Too many failed PIN attempts\"}");
            return;
        }

        // All /api/* endpoints require session PIN strictly via X-Pin header (never URL ?pin=)
        String suppliedPin = headers.get("x-pin");
        if (!constantTimeEquals(sessionPin, suppliedPin)) {
            boolean lockedNow = recordFailedPin(clientIp, nowMs);
            if (lockedNow) {
                sendJson(out, 429, "{\"ok\":false,\"error\":\"Too many failed PIN attempts\"}");
            } else {
                sendJson(out, 401, "{\"ok\":false,\"error\":\"Invalid PIN\"}");
            }
            return;
        }
        clearFailedPin(clientIp);
        resetIdleTimer();

        byte[] bodyBytes = new byte[0];
        if (contentLength > 0) {
            bodyBytes = readExactBytes(in, contentLength);
        }

        if ("GET".equals(method) && "/api/status".equals(path)) {
            sendJson(out, 200, buildStatusJson());
        } else if ("GET".equals(method) && "/api/backup".equals(path)) {
            String backup = BackupRestoreManager.buildBackupJson(appCtx, customStore);
            sendResponse(out, 200, "application/json; charset=utf-8", backup.getBytes("UTF-8"),
                    "attachment; filename=\"android_tv_launcher_backup.json\"");
        } else if ("POST".equals(method) && "/api/ram-boost".equals(path)) {
            SystemStatusHelper.BoostResult res = SystemStatusHelper.boostMemory(appCtx);
            JSONObject obj = new JSONObject();
            obj.put("ok", true);
            obj.put("freedMb", res.freedMb);
            obj.put("availAfterMb", res.availableAfterMb);
            sendJson(out, 200, obj.toString());
        } else if ("POST".equals(method) && "/api/app/rename".equals(path)) {
            String pkg = query.get("pkg");
            String label = query.get("label");
            if (pkg == null || pkg.isEmpty()) {
                JSONObject b = parseJsonBody(bodyBytes);
                if (b != null) {
                    pkg = b.optString("pkg", "");
                    label = b.optString("label", "");
                }
            }
            if (isKnownInstalledPackage(pkg)) {
                if (label != null && label.length() > 80) {
                    label = label.substring(0, 80);
                }
                customStore.setCustomLabel(pkg, label);
                notifyDataMutated();
                sendJson(out, 200, "{\"ok\":true}");
            } else {
                sendJson(out, 400, "{\"ok\":false,\"error\":\"Invalid pkg\"}");
            }
        } else if ("POST".equals(method) && "/api/app/favorite".equals(path)) {
            String pkg = query.get("pkg");
            if (isKnownInstalledPackage(pkg)) {
                repository.toggleFavorite(pkg);
                notifyDataMutated();
                sendJson(out, 200, "{\"ok\":true}");
            } else {
                sendJson(out, 400, "{\"ok\":false,\"error\":\"Invalid pkg\"}");
            }
        } else if ("POST".equals(method) && "/api/app/hide".equals(path)) {
            String pkg = query.get("pkg");
            if (isKnownInstalledPackage(pkg)) {
                if (repository.isHidden(pkg)) {
                    repository.unhidePackage(pkg);
                } else {
                    repository.hidePackage(pkg);
                }
                notifyDataMutated();
                sendJson(out, 200, "{\"ok\":true}");
            } else {
                sendJson(out, 400, "{\"ok\":false,\"error\":\"Invalid pkg\"}");
            }
        } else if ("POST".equals(method) && "/api/upload/wallpaper".equals(path)) {
            if (isValidImageBytes(bodyBytes) && WallpaperManagerHelper.saveBytesAsWallpaper(bodyBytes, uiPrefs)) {
                uiPrefs.setDynamicWallpaperMode(DynamicWallpaperEngine.MODE_STATIC);
                uiPrefs.setLiveShaderMode(LiveShaderWallpaperView.SHADER_OFF);
                notifyWallpaperMutated();
                sendJson(out, 200, "{\"ok\":true}");
            } else {
                sendJson(out, 400, "{\"ok\":false,\"error\":\"Invalid image\"}");
            }
        } else if ("POST".equals(method) && "/api/upload/banner".equals(path)) {
            String pkg = query.get("pkg");
            if (isKnownInstalledPackage(pkg) && isValidImageBytes(bodyBytes)
                    && customStore.saveCustomBannerFromBytes(pkg, bodyBytes)) {
                notifyDataMutated();
                sendJson(out, 200, "{\"ok\":true}");
            } else {
                sendJson(out, 400, "{\"ok\":false,\"error\":\"Invalid banner\"}");
            }
        } else if ("GET".equals(method) && "/api/iptv/status".equals(path)) {
            sendJson(out, 200, buildIptvStatusJson());
        } else if ("POST".equals(method) && "/api/iptv/config".equals(path)) {
            handleIptvConfigPost(out, bodyBytes);
        } else {
            sendJson(out, 404, "{\"ok\":false,\"error\":\"Not found\"}");
        }
    }

    private boolean isIpLockedOut(String ip, long nowMs) {
        PinAttemptState st = pinAttempts.get(ip);
        if (st == null) return false;
        synchronized (st) {
            if (st.lockedUntilMs > nowMs) return true;
            if (st.lockedUntilMs > 0L && nowMs >= st.lockedUntilMs) {
                st.lockedUntilMs = 0L;
                st.failedCount = 0;
            }
            return false;
        }
    }

    private boolean recordFailedPin(String ip, long nowMs) {
        if (pinAttempts.size() >= MAX_TRACKED_IPS && !pinAttempts.containsKey(ip)) {
            pinAttempts.clear();
        }
        PinAttemptState st = pinAttempts.get(ip);
        if (st == null) {
            PinAttemptState created = new PinAttemptState();
            PinAttemptState prev = pinAttempts.putIfAbsent(ip, created);
            st = (prev != null) ? prev : created;
        }
        synchronized (st) {
            st.failedCount++;
            if (st.failedCount >= MAX_FAILED_PIN_ATTEMPTS) {
                st.lockedUntilMs = nowMs + PIN_LOCKOUT_MS;
                return true;
            }
            return false;
        }
    }

    private void clearFailedPin(String ip) {
        pinAttempts.remove(ip);
    }

    private boolean isKnownInstalledPackage(String pkg) {
        if (!isValidPackageName(pkg)) return false;
        Map<String, AppItem> map = (callbacks != null) ? callbacks.getAppsSnapshot() : null;
        return map != null && map.containsKey(pkg);
    }

    static boolean isValidPackageName(String pkg) {
        if (pkg == null || pkg.isEmpty() || pkg.length() > 255) return false;
        if (pkg.contains("..") || pkg.contains(",") || pkg.contains("/") || pkg.contains("\\")) {
            return false;
        }
        return PKG_PATTERN.matcher(pkg).matches();
    }

    static boolean constantTimeEquals(String expected, String supplied) {
        if (expected == null || supplied == null) return false;
        try {
            byte[] a = expected.getBytes("UTF-8");
            byte[] b = supplied.getBytes("UTF-8");
            return MessageDigest.isEqual(a, b);
        } catch (Exception ignored) {
            return false;
        }
    }

    static boolean isValidImageMagic(byte[] data) {
        if (data == null || data.length < 12) return false;
        // JPEG: FF D8 FF
        if ((data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8 && (data[2] & 0xFF) == 0xFF) {
            return true;
        }
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if ((data[0] & 0xFF) == 0x89 && data[1] == 0x50 && data[2] == 0x4E && data[3] == 0x47
                && data[4] == 0x0D && data[5] == 0x0A && data[6] == 0x1A && data[7] == 0x0A) {
            return true;
        }
        // WebP: RIFF....WEBP
        if (data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F'
                && data[8] == 'W' && data[9] == 'E' && data[10] == 'B' && data[11] == 'P') {
            return true;
        }
        return false;
    }

    private static boolean isValidImageBytes(byte[] data) {
        if (!isValidImageMagic(data)) return false;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
            return bounds.outWidth > 0 && bounds.outHeight > 0
                    && bounds.outWidth <= MAX_IMAGE_DIM && bounds.outHeight <= MAX_IMAGE_DIM;
        } catch (Exception ignored) {
            return false;
        }
    }

    static boolean isAllowedClientAddress(InetAddress addr) {
        if (addr == null) return false;
        if (addr.isLoopbackAddress() || addr.isSiteLocalAddress() || addr.isLinkLocalAddress()) {
            return true;
        }
        return false;
    }

    private static boolean isValidPortString(String portStr) {
        if (portStr == null || portStr.isEmpty() || portStr.length() > 5) return false;
        for (int i = 0; i < portStr.length(); i++) {
            char c = portStr.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        int port = Integer.parseInt(portStr);
        return port >= 1 && port <= 65535;
    }

    static boolean isAllowedHostHeader(String hostHeader) {
        if (hostHeader == null) return false;
        String h = hostHeader.trim().toLowerCase(Locale.US);
        if (h.isEmpty()) return false;
        // Strip and strictly validate optional port for IPv4/hostname or bracketed IPv6
        if (h.startsWith("[")) {
            int close = h.indexOf(']');
            if (close <= 1) return false;
            String rest = h.substring(close + 1);
            if (!rest.isEmpty()) {
                if (!rest.startsWith(":") || !isValidPortString(rest.substring(1))) {
                    return false;
                }
            }
            h = h.substring(1, close);
        } else {
            int colon = h.indexOf(':');
            if (colon >= 0) {
                if (colon == 0 || !isValidPortString(h.substring(colon + 1))) {
                    return false;
                }
                h = h.substring(0, colon);
            }
        }
        if ("localhost".equals(h) || "127.0.0.1".equals(h) || "::1".equals(h)) {
            return true;
        }
        // Only numeric RFC1918 / link-local IPv4 literals allowed (blocks DNS rebinding domains)
        String[] octets = h.split("\\.", -1);
        if (octets.length != 4) return false;
        int[] n = new int[4];
        try {
            for (int i = 0; i < 4; i++) {
                String oct = octets[i];
                if (oct.isEmpty() || oct.length() > 3) return false;
                for (int j = 0; j < oct.length(); j++) {
                    char c = oct.charAt(j);
                    if (c < '0' || c > '9') return false;
                }
                n[i] = Integer.parseInt(oct);
                if (n[i] < 0 || n[i] > 255) return false;
            }
        } catch (Exception e) {
            return false;
        }
        if (n[0] == 10) return true;
        if (n[0] == 127) return true;
        if (n[0] == 172 && n[1] >= 16 && n[1] <= 31) return true;
        if (n[0] == 192 && n[1] == 168) return true;
        if (n[0] == 169 && n[1] == 254) return true;
        return false;
    }

    private String buildIptvStatusJson() throws Exception {
        IptvRepository iptv = IptvRepository.getInstance(appCtx);
        int mode = iptv.getMode();
        String modeStr = (mode == IptvRepository.MODE_M3U) ? "m3u"
                : (mode == IptvRepository.MODE_XTREAM ? "xtream" : "off");
        JSONObject obj = new JSONObject();
        obj.put("ok", true);
        obj.put("mode", modeStr);
        obj.put("serverHost", iptv.getSafeServerHost());
        obj.put("channelCount", iptv.getChannelCount());
        obj.put("useHls", iptv.isUseHls());
        return obj.toString();
    }

    private void handleIptvConfigPost(OutputStream out, byte[] bodyBytes) throws Exception {
        JSONObject b = parseJsonBody(bodyBytes);
        if (b == null) {
            sendJson(out, 400, "{\"ok\":false,\"error\":\"Invalid JSON\"}");
            return;
        }
        IptvRepository iptv = IptvRepository.getInstance(appCtx);
        String mode = b.optString("mode", "").trim().toLowerCase(Locale.US);
        boolean useHls = b.optBoolean("useHls", iptv.isUseHls());

        if ("off".equals(mode)) {
            iptv.clearAll();
            notifyDataMutated();
            sendJson(out, 200, "{\"ok\":true,\"channelCount\":0}");
            return;
        }

        if ("m3u".equals(mode)) {
            String url = b.optString("url", "").trim();
            if (!IptvM3uParser.isAllowedStreamUrl(url)) {
                sendJson(out, 400, "{\"ok\":false,\"error\":\"Invalid URL scheme\"}");
                return;
            }
            IptvXtreamClient.Config detected = IptvXtreamClient.fromUrl(url);
            if (detected != null) {
                iptv.saveXtreamConfig(new IptvXtreamClient.Config(
                        detected.server, detected.username, detected.password, useHls));
            } else {
                iptv.saveM3uConfig(url);
                iptv.setUseHls(useHls);
            }
        } else if ("xtream".equals(mode)) {
            String serverRaw = b.optString("server", "").trim();
            String user = b.optString("username", "").trim();
            String pass = b.optString("password", "").trim();
            String normServer = IptvXtreamClient.normalizeServer(serverRaw);
            if (normServer == null || user.isEmpty() || pass.isEmpty()) {
                sendJson(out, 400, "{\"ok\":false,\"error\":\"Invalid Xtream config\"}");
                return;
            }
            iptv.saveXtreamConfig(new IptvXtreamClient.Config(normServer, user, pass, useHls));
        } else {
            sendJson(out, 400, "{\"ok\":false,\"error\":\"Invalid mode\"}");
            return;
        }

        try {
            int count = iptv.syncBlocking();
            notifyDataMutated();
            JSONObject res = new JSONObject();
            res.put("ok", true);
            res.put("channelCount", count);
            sendJson(out, 200, res.toString());
        } catch (Exception e) {
            JSONObject err = new JSONObject();
            err.put("ok", false);
            err.put("error", e.getMessage() != null ? e.getMessage() : "Sync failed");
            sendJson(out, 400, err.toString());
        }
    }

    private String resolveAppVersionName() {
        return UpdateChecker.getCurrentVersionName(appCtx);
    }

    private String buildStatusJson() throws Exception {
        JSONObject root = new JSONObject();
        root.put("ok", true);
        root.put("app", "Fast TV Launcher");
        root.put("version", resolveAppVersionName());
        root.put("freeRamMb", SystemStatusHelper.getAvailableRamMb(appCtx));
        root.put("totalRamMb", SystemStatusHelper.getTotalRamMb(appCtx));

        Map<String, AppItem> map = (callbacks != null) ? callbacks.getAppsSnapshot() : null;
        JSONArray arr = new JSONArray();
        int favCount = 0;
        int hiddenCount = 0;
        if (map != null) {
            List<AppItem> list = repository.getOrderedAppsForDrawer(map, true);
            for (AppItem a : list) {
                boolean hidden = repository.isHidden(a.packageName);
                if (hidden) hiddenCount++;
                if (a.isFavorite) favCount++;
                JSONObject o = new JSONObject();
                o.put("pkg", a.packageName);
                o.put("label", a.getDisplayLabel());
                o.put("favorite", a.isFavorite);
                o.put("hidden", hidden);
                arr.put(o);
            }
        }
        root.put("favoritesCount", favCount);
        root.put("hiddenCount", hiddenCount);
        root.put("apps", arr);
        return root.toString();
    }

    private void notifyDataMutated() {
        if (callbacks == null) return;
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                callbacks.onDataMutatedFromWeb();
            }
        });
    }

    private void notifyWallpaperMutated() {
        if (callbacks == null) return;
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                callbacks.onWallpaperMutatedFromWeb();
            }
        });
    }

    private static JSONObject parseJsonBody(byte[] body) {
        if (body == null || body.length == 0) return null;
        try {
            return new JSONObject(new String(body, "UTF-8"));
        } catch (Exception ignored) {
            return null;
        }
    }

    private static void parseQuery(String qs, Map<String, String> out) {
        if (qs == null || qs.isEmpty()) return;
        for (String pair : qs.split("&")) {
            int eq = pair.indexOf('=');
            try {
                if (eq > 0) {
                    String k = URLDecoder.decode(pair.substring(0, eq), "UTF-8");
                    String v = URLDecoder.decode(pair.substring(eq + 1), "UTF-8");
                    out.put(k, v);
                }
            } catch (Exception ignored) {}
        }
    }

    private static String readLine(InputStream in) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        int prev = -1;
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') break;
            if (prev == '\r') baos.write(prev);
            if (b != '\r') baos.write(b);
            prev = b;
            if (baos.size() > 8192) break;
        }
        if (b == -1 && baos.size() == 0) return null;
        return new String(baos.toByteArray(), "UTF-8");
    }

    private static byte[] readExactBytes(InputStream in, int len) throws Exception {
        byte[] buf = new byte[len];
        int off = 0;
        while (off < len) {
            int r = in.read(buf, off, len - off);
            if (r < 0) break;
            off += r;
        }
        if (off == len) return buf;
        byte[] trimmed = new byte[off];
        System.arraycopy(buf, 0, trimmed, 0, off);
        return trimmed;
    }

    private static void sendJson(OutputStream out, int code, String json) throws Exception {
        sendResponse(out, code, "application/json; charset=utf-8", json.getBytes("UTF-8"), null);
    }

    private static String statusTextFor(int code) {
        switch (code) {
            case 200: return "OK";
            case 400: return "Bad Request";
            case 401: return "Unauthorized";
            case 403: return "Forbidden";
            case 404: return "Not Found";
            case 413: return "Payload Too Large";
            case 429: return "Too Many Requests";
            default: return "Error";
        }
    }

    private static void sendResponse(
            OutputStream out,
            int code,
            String contentType,
            byte[] body,
            String contentDisposition) throws Exception {
        StringBuilder sb = new StringBuilder();
        sb.append("HTTP/1.1 ").append(code).append(" ").append(statusTextFor(code)).append("\r\n");
        sb.append("Content-Type: ").append(contentType).append("\r\n");
        sb.append("Content-Length: ").append(body.length).append("\r\n");
        sb.append("Cache-Control: no-store\r\n");
        sb.append("X-Content-Type-Options: nosniff\r\n");
        sb.append("X-Frame-Options: DENY\r\n");
        sb.append("Referrer-Policy: no-referrer\r\n");
        if (code == 429) {
            sb.append("Retry-After: 60\r\n");
        }
        if (contentDisposition != null) {
            sb.append("Content-Disposition: ").append(contentDisposition).append("\r\n");
        }
        sb.append("Connection: close\r\n\r\n");
        out.write(sb.toString().getBytes("UTF-8"));
        out.write(body);
        out.flush();
    }

    public static String resolveLocalIpv4() {
        try {
            Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
            while (ifaces != null && ifaces.hasMoreElements()) {
                NetworkInterface ni = ifaces.nextElement();
                if (!ni.isUp() || ni.isLoopback()) continue;
                Enumeration<InetAddress> addrs = ni.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress()) {
                        return addr.getHostAddress();
                    }
                }
            }
        } catch (Exception ignored) {}
        return "127.0.0.1";
    }

    static String buildWebUiHtml() {
        return buildWebUiHtmlForLang(L10n.LANG_TR);
    }

    static String buildWebUiHtmlForLang(int lang) {
        String langAttr = (lang == L10n.LANG_EN) ? "en" : (lang == L10n.LANG_DE ? "de" : "tr");
        String enterPin = escapeHtml(L10n.tForLang(lang, "web_enter_pin"));
        String pinPlaceholder = escapeHtml(L10n.tForLang(lang, "web_pin_placeholder"));
        String connectLbl = escapeHtml(L10n.tForLang(lang, "web_connect"));
        String quickActions = escapeHtml(L10n.tForLang(lang, "web_quick_actions"));
        String boostRam = escapeHtml(L10n.tForLang(lang, "key_ram"));
        String dlBackupLbl = escapeHtml(L10n.tForLang(lang, "web_download_backup"));
        String uploadWp = escapeHtml(L10n.tForLang(lang, "web_upload_wp"));
        String iptvTitle = escapeHtml(L10n.tForLang(lang, "iptv_title"));
        String iptvM3uHint = escapeHtml(L10n.tForLang(lang, "iptv_m3u_hint"));
        String iptvServerLbl = escapeHtml(L10n.tForLang(lang, "iptv_xtream_server"));
        String iptvUserLbl = escapeHtml(L10n.tForLang(lang, "iptv_xtream_user"));
        String iptvPassLbl = escapeHtml(L10n.tForLang(lang, "iptv_xtream_pass"));
        String iptvSaveLbl = escapeHtml(L10n.tForLang(lang, "web_iptv_save"));
        String iptvClearLbl = escapeHtml(L10n.tForLang(lang, "iptv_clear"));
        String appsTitle = escapeHtml(L10n.tForLang(lang, "apps"));

        String jsTooMany = escapeJs(L10n.tForLang(lang, "web_too_many_pins"));
        String jsWrongPin = escapeJs(L10n.tForLang(lang, "pin_wrong"));
        String jsFreeRam = escapeJs(L10n.tForLang(lang, "web_free_ram"));
        String jsFavShort = escapeJs(L10n.tForLang(lang, "web_fav_short"));
        String jsRenameBtn = escapeJs(L10n.tForLang(lang, "web_rename_btn"));
        String jsShowBtn = escapeJs(L10n.tForLang(lang, "web_show_btn"));
        String jsHideBtn = escapeJs(L10n.tForLang(lang, "web_hide_btn"));
        String jsNewName = escapeJs(L10n.tForLang(lang, "web_new_name_prompt"));
        String jsWpUpdated = escapeJs(L10n.tForLang(lang, "web_wp_updated"));
        String jsInvalidImg = escapeJs(L10n.tForLang(lang, "web_invalid_img"));
        String jsIptvSaved = escapeJs(L10n.tForLang(lang, "web_iptv_saved"));
        String jsIptvChSuffix = escapeJs(L10n.tForLang(lang, "iptv_channels_suffix"));
        String jsIptvCleared = escapeJs(L10n.tForLang(lang, "iptv_cleared"));
        String jsIptvErr = escapeJs(L10n.tForLang(lang, "iptv_invalid_url"));

        return "<!doctype html><html lang='" + langAttr + "'><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<title>Fast TV Launcher (FTL) — Web Studio</title>"
                + "<style>body{font-family:system-ui,sans-serif;background:#0b111d;color:#f1f5f9;margin:0;padding:18px}"
                + ".card{background:#151e2e;border:1px solid #26334a;border-radius:14px;padding:16px;margin-bottom:14px}"
                + "h1{font-size:20px;margin:0 0 6px}button{background:#38bdf8;color:#08101c;border:0;border-radius:9px;"
                + "padding:9px 14px;font-weight:600;cursor:pointer;margin:4px 4px 0 0}button.sec{background:#26334a;color:#e2e8f0}"
                + "input,select{background:#0b111d;color:#fff;border:1px solid #334155;border-radius:8px;padding:8px 10px}"
                + ".row{display:flex;justify-content:space-between;align-items:center;padding:8px 0;border-bottom:1px solid #1e293b;gap:8px}"
                + ".pkg{font-size:11px;color:#94a3b8}.field{margin-top:8px;display:flex;flex-wrap:wrap;gap:6px}</style></head><body>"
                + "<div class='card'><h1>Fast TV Launcher (FTL) — Web Studio</h1>"
                + "<div id='meta'>" + enterPin + "</div>"
                + "<div style='margin-top:10px'><input id='pin' placeholder='" + pinPlaceholder + "' maxlength='4' style='width:120px'>"
                + " <button id='btnConnect'>" + connectLbl + "</button></div></div>"
                + "<div id='panel' style='display:none'>"
                + "<div class='card'><b>" + quickActions + "</b><div style='margin-top:8px'>"
                + "<button id='btnBoost'>" + boostRam + "</button>"
                + "<button class='sec' id='btnBackup'>" + dlBackupLbl + "</button>"
                + "</div><div style='margin-top:10px'>" + uploadWp + ": <input id='wpFile' type='file' accept='image/*'></div></div>"
                + "<div class='card'><b>" + iptvTitle + "</b> <span id='iptvMeta' class='pkg'></span>"
                + "<div class='field'><select id='iptvMode'><option value='m3u'>M3U / M3U8 URL</option><option value='xtream'>Xtream Codes</option></select>"
                + "<select id='iptvFmt'><option value='hls'>HLS (.m3u8)</option><option value='ts'>MPEG-TS (.ts)</option></select></div>"
                + "<div id='iptvM3uBox' class='field'><input id='iptvUrl' placeholder='" + iptvM3uHint + "' style='flex:1;min-width:220px'></div>"
                + "<div id='iptvXtBox' class='field' style='display:none'><input id='iptvSrv' placeholder='" + iptvServerLbl + "' style='flex:1;min-width:180px'>"
                + "<input id='iptvUser' placeholder='" + iptvUserLbl + "' style='width:130px'>"
                + "<input id='iptvPass' type='password' placeholder='" + iptvPassLbl + "' style='width:130px'></div>"
                + "<div style='margin-top:8px'><button id='btnIptvSave'>" + iptvSaveLbl + "</button>"
                + "<button class='sec' id='btnIptvClear'>" + iptvClearLbl + "</button></div></div>"
                + "<div class='card'><b>" + appsTitle + "</b><div id='apps'></div></div></div>"
                + "<script>let P='';async function req(u,o){o=o||{};o.headers=Object.assign({'X-Pin':P},o.headers||{});return fetch(u,o);}"
                + "function mkBtn(txt,cls,fn){let b=document.createElement('button');b.className=cls;b.textContent=txt;b.addEventListener('click',fn);return b;}"
                + "function toggleIptvMode(){let xt=document.getElementById('iptvMode').value==='xtream';"
                + "document.getElementById('iptvM3uBox').style.display=xt?'none':'flex';"
                + "document.getElementById('iptvXtBox').style.display=xt?'flex':'none';}"
                + "async function loadIptv(){let r=await req('/api/iptv/status');if(!r.ok)return;let d=await r.json();"
                + "document.getElementById('iptvMeta').textContent=d.channelCount>0?(d.channelCount+'" + jsIptvChSuffix + "'+(d.serverHost?' · '+d.serverHost:'')):'';}"
                + "async function saveIptv(){let m=document.getElementById('iptvMode').value;let hls=document.getElementById('iptvFmt').value==='hls';"
                + "let payload=m==='xtream'?{mode:'xtream',server:document.getElementById('iptvSrv').value,username:document.getElementById('iptvUser').value,password:document.getElementById('iptvPass').value,useHls:hls}:{mode:'m3u',url:document.getElementById('iptvUrl').value,useHls:hls};"
                + "let r=await req('/api/iptv/config',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(payload)});"
                + "let d=await r.json();if(r.ok&&d.ok){alert('" + jsIptvSaved + ": '+d.channelCount+'" + jsIptvChSuffix + "');loadIptv();}else{alert(d.error||'" + jsIptvErr + "');}}"
                + "async function clearIptv(){let r=await req('/api/iptv/config',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({mode:'off'})});"
                + "if(r.ok){alert('" + jsIptvCleared + "');loadIptv();}}"
                + "async function load(){P=document.getElementById('pin').value.trim();let r=await req('/api/status');"
                + "if(r.status===429){alert('" + jsTooMany + "');return;}"
                + "if(!r.ok){alert('" + jsWrongPin + "');return;}let d=await r.json();document.getElementById('panel').style.display='block';"
                + "document.getElementById('meta').textContent='v'+d.version+' · " + jsFreeRam + ": '+d.freeRamMb+'/'+d.totalRamMb+' MB · " + jsFavShort + ": '+d.favoritesCount;"
                + "let wrap=document.getElementById('apps');while(wrap.firstChild)wrap.removeChild(wrap.firstChild);"
                + "for(let a of d.apps){let row=document.createElement('div');row.className='row';"
                + "let left=document.createElement('div');let title=document.createElement('b');title.textContent=a.label;"
                + "let sub=document.createElement('div');sub.className='pkg';sub.textContent=a.pkg;"
                + "left.appendChild(title);left.appendChild(sub);"
                + "let right=document.createElement('div');"
                + "right.appendChild(mkBtn('" + jsRenameBtn + "','sec',()=>ren(a.pkg,a.label)));"
                + "right.appendChild(mkBtn(a.favorite?'★':'☆','sec',()=>act('/api/app/favorite?pkg='+encodeURIComponent(a.pkg))));"
                + "right.appendChild(mkBtn(a.hidden?'" + jsShowBtn + "':'" + jsHideBtn + "','sec',()=>act('/api/app/hide?pkg='+encodeURIComponent(a.pkg))));"
                + "row.appendChild(left);row.appendChild(right);wrap.appendChild(row);}loadIptv();}"
                + "async function act(u){await req(u,{method:'POST'});load();}"
                + "async function ren(p,cur){let n=prompt('" + jsNewName + "',cur);if(n!==null){await req('/api/app/rename?pkg='+encodeURIComponent(p)+'&label='+encodeURIComponent(n),{method:'POST'});load();}}"
                + "async function boost(){let r=await req('/api/ram-boost',{method:'POST'});if(!r.ok)return;let d=await r.json();alert('" + jsFreeRam + ": '+d.availAfterMb+' MB (+'+d.freedMb+' MB)');load();}"
                + "async function dlBackup(){let r=await req('/api/backup');if(!r.ok)return;let b=await r.blob();let u=URL.createObjectURL(b);"
                + "let a=document.createElement('a');a.href=u;a.download='fast_tv_launcher_backup.json';document.body.appendChild(a);a.click();a.remove();URL.revokeObjectURL(u);}"
                + "async function upWp(el){if(!el.files[0])return;let r=await req('/api/upload/wallpaper',{method:'POST',body:el.files[0]});if(r.ok)alert('" + jsWpUpdated + "');else alert('" + jsInvalidImg + "');}"
                + "document.getElementById('btnConnect').addEventListener('click',load);"
                + "document.getElementById('btnBoost').addEventListener('click',boost);"
                + "document.getElementById('btnBackup').addEventListener('click',dlBackup);"
                + "document.getElementById('wpFile').addEventListener('change',function(){upWp(this);});"
                + "document.getElementById('iptvMode').addEventListener('change',toggleIptvMode);"
                + "document.getElementById('btnIptvSave').addEventListener('click',saveIptv);"
                + "document.getElementById('btnIptvClear').addEventListener('click',clearIptv);"
                + "</script></body></html>";
    }

    private static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("'", "&#39;")
                .replace("\"", "&quot;");
    }

    private static String escapeJs(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\"", "\\\"")
                .replace("\r", "\\r")
                .replace("\n", "\\n")
                .replace("<", "\\u003c")
                .replace(">", "\\u003e");
    }
}
