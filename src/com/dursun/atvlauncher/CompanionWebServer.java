package com.dursun.atvlauncher;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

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
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * On-demand, zero-dependency local LAN Web Studio server.
 * Starts ONLY when the user opens "Telefondan Yönet (Web)" and shuts down completely
 * when the dialog closes (0 KB RAM / 0% CPU when not in use).
 * Protected by a fresh per-session 4-digit PIN displayed on the TV screen.
 */
public final class CompanionWebServer {

    public interface WebCallbacks {
        Map<String, AppItem> getAppsSnapshot();
        void onDataMutatedFromWeb();
        void onWallpaperMutatedFromWeb();
    }

    private static final int BASE_PORT = 8787;
    private static final int MAX_UPLOAD_BYTES = 8 * 1024 * 1024; // 8 MB safety cap

    private final Context appCtx;
    private final AppRepository repository;
    private final UiPreferences uiPrefs;
    private final TileCustomizationStore customStore;
    private final WebCallbacks callbacks;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private ServerSocket serverSocket;
    private ExecutorService executor;
    private volatile boolean running = false;
    private int boundPort = BASE_PORT;
    private String sessionPin = "0000";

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
        sessionPin = String.format(Locale.US, "%04d", 1000 + new Random().nextInt(9000));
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
        executor = Executors.newSingleThreadExecutor();
        executor.execute(new Runnable() {
            @Override
            public void run() {
                while (running && serverSocket != null && !serverSocket.isClosed()) {
                    Socket client = null;
                    try {
                        client = serverSocket.accept();
                        client.setSoTimeout(8000);
                        handleClient(client);
                    } catch (Exception ignored) {
                    } finally {
                        if (client != null) {
                            try { client.close(); } catch (Exception ignored) {}
                        }
                    }
                }
            }
        });

        String ip = resolveLocalIpv4();
        return "http://" + ip + ":" + boundPort;
    }

    public String getSessionPin() {
        return sessionPin;
    }

    public int getBoundPort() {
        return boundPort;
    }

    public boolean isRunning() {
        return running;
    }

    public void stop() {
        running = false;
        if (serverSocket != null) {
            try { serverSocket.close(); } catch (Exception ignored) {}
            serverSocket = null;
        }
        if (executor != null) {
            try { executor.shutdownNow(); } catch (Exception ignored) {}
            executor = null;
        }
    }

    private void handleClient(Socket socket) throws Exception {
        BufferedInputStream in = new BufferedInputStream(socket.getInputStream());
        OutputStream out = socket.getOutputStream();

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
        String line;
        while ((line = readLine(in)) != null && !line.isEmpty()) {
            int colon = line.indexOf(':');
            if (colon > 0) {
                String k = line.substring(0, colon).trim().toLowerCase(Locale.US);
                String v = line.substring(colon + 1).trim();
                headers.put(k, v);
                if ("content-length".equals(k)) {
                    try { contentLength = Integer.parseInt(v); } catch (Exception ignored) {}
                }
            }
        }

        byte[] bodyBytes = new byte[0];
        if (contentLength > 0 && contentLength <= MAX_UPLOAD_BYTES) {
            bodyBytes = readExactBytes(in, contentLength);
        }

        if ("GET".equals(method) && ("/".equals(path) || "/index.html".equals(path))) {
            sendResponse(out, 200, "text/html; charset=utf-8", buildWebUiHtml().getBytes("UTF-8"), null);
            return;
        }

        // All /api/* endpoints require session PIN via X-Pin header or ?pin= query param
        String suppliedPin = headers.get("x-pin");
        if (suppliedPin == null || suppliedPin.isEmpty()) {
            suppliedPin = query.get("pin");
        }
        if (!sessionPin.equals(suppliedPin)) {
            sendJson(out, 401, "{\"ok\":false,\"error\":\"Invalid PIN\"}");
            return;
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
            if (pkg != null && !pkg.isEmpty()) {
                customStore.setCustomLabel(pkg, label);
                notifyDataMutated();
                sendJson(out, 200, "{\"ok\":true}");
            } else {
                sendJson(out, 400, "{\"ok\":false,\"error\":\"Missing pkg\"}");
            }
        } else if ("POST".equals(method) && "/api/app/favorite".equals(path)) {
            String pkg = query.get("pkg");
            if (pkg != null && !pkg.isEmpty()) {
                repository.toggleFavorite(pkg);
                notifyDataMutated();
                sendJson(out, 200, "{\"ok\":true}");
            } else {
                sendJson(out, 400, "{\"ok\":false,\"error\":\"Missing pkg\"}");
            }
        } else if ("POST".equals(method) && "/api/app/hide".equals(path)) {
            String pkg = query.get("pkg");
            if (pkg != null && !pkg.isEmpty()) {
                if (repository.isHidden(pkg)) {
                    repository.unhidePackage(pkg);
                } else {
                    repository.hidePackage(pkg);
                }
                notifyDataMutated();
                sendJson(out, 200, "{\"ok\":true}");
            } else {
                sendJson(out, 400, "{\"ok\":false,\"error\":\"Missing pkg\"}");
            }
        } else if ("POST".equals(method) && "/api/upload/wallpaper".equals(path)) {
            if (bodyBytes.length > 0 && WallpaperManagerHelper.saveBytesAsWallpaper(bodyBytes, uiPrefs)) {
                uiPrefs.setDynamicWallpaperMode(DynamicWallpaperEngine.MODE_STATIC);
                uiPrefs.setLiveShaderMode(LiveShaderWallpaperView.SHADER_OFF);
                notifyWallpaperMutated();
                sendJson(out, 200, "{\"ok\":true}");
            } else {
                sendJson(out, 400, "{\"ok\":false,\"error\":\"Invalid image\"}");
            }
        } else if ("POST".equals(method) && "/api/upload/banner".equals(path)) {
            String pkg = query.get("pkg");
            if (pkg != null && !pkg.isEmpty() && bodyBytes.length > 0
                    && customStore.saveCustomBannerFromBytes(pkg, bodyBytes)) {
                notifyDataMutated();
                sendJson(out, 200, "{\"ok\":true}");
            } else {
                sendJson(out, 400, "{\"ok\":false,\"error\":\"Invalid banner\"}");
            }
        } else {
            sendJson(out, 404, "{\"ok\":false,\"error\":\"Not found\"}");
        }
    }

    private String buildStatusJson() throws Exception {
        JSONObject root = new JSONObject();
        root.put("ok", true);
        root.put("app", "Android Tv Launcher");
        root.put("version", "11.0");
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

    private static void sendResponse(
            OutputStream out,
            int code,
            String contentType,
            byte[] body,
            String contentDisposition) throws Exception {
        String statusText = (code == 200) ? "OK"
                : (code == 401 ? "Unauthorized" : (code == 400 ? "Bad Request" : "Not Found"));
        StringBuilder sb = new StringBuilder();
        sb.append("HTTP/1.1 ").append(code).append(" ").append(statusText).append("\r\n");
        sb.append("Content-Type: ").append(contentType).append("\r\n");
        sb.append("Content-Length: ").append(body.length).append("\r\n");
        sb.append("Cache-Control: no-store\r\n");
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

    private static String buildWebUiHtml() {
        return "<!doctype html><html><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<title>Android Tv Launcher v11 Web Studio</title>"
                + "<style>body{font-family:system-ui,sans-serif;background:#0b111d;color:#f1f5f9;margin:0;padding:18px}"
                + ".card{background:#151e2e;border:1px solid #26334a;border-radius:14px;padding:16px;margin-bottom:14px}"
                + "h1{font-size:20px;margin:0 0 6px}button{background:#38bdf8;color:#08101c;border:0;border-radius:9px;"
                + "padding:9px 14px;font-weight:600;cursor:pointer;margin:4px 4px 0 0}button.sec{background:#26334a;color:#e2e8f0}"
                + "input{background:#0b111d;color:#fff;border:1px solid #334155;border-radius:8px;padding:8px 10px}"
                + ".row{display:flex;justify-content:space-between;align-items:center;padding:8px 0;border-bottom:1px solid #1e293b;gap:8px}"
                + "</style></head><body>"
                + "<div class='card'><h1>Android Tv Launcher v11 — Web Studio</h1>"
                + "<div id='meta'>TV ekranındaki 4 haneli PIN kodunu girin</div>"
                + "<div style='margin-top:10px'><input id='pin' placeholder='4 Haneli PIN' maxlength='4' style='width:120px'>"
                + " <button onclick='load()'>Bağlan</button></div></div>"
                + "<div id='panel' style='display:none'>"
                + "<div class='card'><b>Hızlı İşlemler</b><div style='margin-top:8px'>"
                + "<button onclick='boost()'>RAM Temizle</button>"
                + "<button class='sec' onclick='dlBackup()'>JSON Yedek İndir</button>"
                + "</div><div style='margin-top:10px'>Duvar Kağıdı Yükle: <input type='file' accept='image/*' onchange='upWp(this)'></div></div>"
                + "<div class='card'><b>Uygulamalar</b><div id='apps'></div></div></div>"
                + "<script>let P='';async function req(u,o){o=o||{};o.headers=Object.assign({'X-Pin':P},o.headers||{});return fetch(u,o);}"
                + "async function load(){P=document.getElementById('pin').value.trim();let r=await req('/api/status');"
                + "if(!r.ok){alert('Hatalı PIN');return;}let d=await r.json();document.getElementById('panel').style.display='block';"
                + "document.getElementById('meta').textContent='v'+d.version+' · Boş RAM: '+d.freeRamMb+'/'+d.totalRamMb+' MB · Favori: '+d.favoritesCount;"
                + "let h='';for(let a of d.apps){h+=\"<div class='row'><div><b>\"+a.label+\"</b><div style='font-size:11px;color:#94a3b8'>\"+a.pkg+\"</div></div><div>\""
                + "+\"<button class='sec' onclick=\\\"ren('\"+a.pkg+\"','\"+a.label.replace(/'/g,'')+\"')\\\">Ad</button>\""
                + "+\"<button class='sec' onclick=\\\"act('/api/app/favorite?pkg=\"+encodeURIComponent(a.pkg)+\"')\\\">\"+(a.favorite?'★':'☆')+\"</button>\""
                + "+\"<button class='sec' onclick=\\\"act('/api/app/hide?pkg=\"+encodeURIComponent(a.pkg)+\"')\\\">\"+(a.hidden?'Göster':'Gizle')+\"</button></div></div>\";}"
                + "document.getElementById('apps').innerHTML=h;}"
                + "async function act(u){await req(u,{method:'POST'});load();}"
                + "async function ren(p,cur){let n=prompt('Yeni ad:',cur);if(n!==null){await req('/api/app/rename?pkg='+encodeURIComponent(p)+'&label='+encodeURIComponent(n),{method:'POST'});load();}}"
                + "async function boost(){let r=await req('/api/ram-boost',{method:'POST'});let d=await r.json();alert('Boş RAM: '+d.availAfterMb+' MB (+'+d.freedMb+' MB)');load();}"
                + "function dlBackup(){window.location='/api/backup?pin='+encodeURIComponent(P);}"
                + "async function upWp(el){if(!el.files[0])return;let r=await req('/api/upload/wallpaper',{method:'POST',body:el.files[0]});if(r.ok)alert('Duvar kağıdı güncellendi!');}"
                + "</script></body></html>";
    }
}
