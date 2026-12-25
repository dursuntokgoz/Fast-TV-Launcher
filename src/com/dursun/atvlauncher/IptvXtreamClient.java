package com.dursun.atvlauncher;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pure Java 8 Xtream Codes API client (HttpURLConnection + org.json).
 * Never logs credentials or credentialed URLs.
 */
public final class IptvXtreamClient {

    private static final int CONNECT_TIMEOUT_MS = 8000;
    private static final int READ_TIMEOUT_MS = 15000;
    private static final int MAX_REDIRECTS = 4;
    private static final int MAX_JSON_BYTES = 15 * 1024 * 1024; // 15 MB

    public static final class Config {
        public final String server;
        public final String username;
        public final String password;
        public final boolean useHls;

        public Config(String server, String username, String password, boolean useHls) {
            this.server = (server != null) ? server : "";
            this.username = (username != null) ? username : "";
            this.password = (password != null) ? password : "";
            this.useHls = useHls;
        }
    }

    private IptvXtreamClient() {}

    /**
     * Normalizes user-entered server addresses such as "host:8080", "http://host:8080/",
     * or "https://panel.example.com/get.php?..." to "http(s)://host[:port]".
     * Returns null if invalid or uses a disallowed scheme or userinfo.
     */
    public static String normalizeServer(String raw) {
        if (raw == null) return null;
        String s = raw.trim();
        if (s.isEmpty() || s.length() > 1024) return null;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c <= 0x1F || c == 0x7F || c == ' ') return null;
        }
        String lower = s.toLowerCase(Locale.US);
        if (lower.contains("://")) {
            if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
                return null;
            }
        } else {
            // Reject schemes like file:, javascript:, content:
            int colon = s.indexOf(':');
            if (colon > 0) {
                String afterColon = s.substring(colon + 1);
                boolean looksLikePort = !afterColon.isEmpty()
                        && Character.isDigit(afterColon.charAt(0));
                if (!looksLikePort) {
                    return null;
                }
            }
            s = "http://" + s;
        }
        try {
            URI uri = URI.create(s);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (scheme == null || host == null || host.trim().isEmpty()) {
                return null;
            }
            if (uri.getUserInfo() != null) {
                return null;
            }
            String sl = scheme.toLowerCase(Locale.US);
            if (!"http".equals(sl) && !"https".equals(sl)) {
                return null;
            }
            int port = uri.getPort();
            StringBuilder out = new StringBuilder();
            out.append(sl).append("://").append(host);
            if (port > 0) {
                if (("http".equals(sl) && port != 80) || ("https".equals(sl) && port != 443)) {
                    out.append(":").append(port);
                }
            }
            return out.toString();
        } catch (Exception ignored) {
            return null;
        }
    }

    /**
     * Parses a pasted Xtream get.php or player_api.php URL containing username & password
     * query parameters into a Config. Returns null if the URL is not a credentialed Xtream URL.
     */
    public static Config fromUrl(String raw) {
        if (raw == null) return null;
        String s = raw.trim();
        if (s.isEmpty()) return null;
        String base = normalizeServer(s);
        if (base == null) return null;
        try {
            URI uri = URI.create(s.contains("://") ? s : ("http://" + s));
            String path = uri.getPath();
            String query = uri.getRawQuery();
            if (query == null || query.isEmpty()) return null;
            String pl = (path != null) ? path.toLowerCase(Locale.US) : "";
            boolean isXtreamPath = pl.endsWith("/get.php") || pl.endsWith("/player_api.php")
                    || pl.equals("get.php") || pl.equals("player_api.php");
            Map<String, String> params = parseQueryParams(query);
            String user = params.get("username");
            String pass = params.get("password");
            if (user == null || user.isEmpty() || pass == null || pass.isEmpty()) {
                return null;
            }
            if (!isXtreamPath && !params.containsKey("type")) {
                return null;
            }
            String output = params.get("output");
            boolean useHls = (output == null) || !"ts".equalsIgnoreCase(output);
            return new Config(base, user, pass, useHls);
        } catch (Exception ignored) {
            return null;
        }
    }

    public static String buildLiveUrl(Config cfg, long streamId) {
        if (cfg == null) return "";
        String base = normalizeServer(cfg.server);
        if (base == null) return "";
        String ext = cfg.useHls ? "m3u8" : "ts";
        return base + "/live/" + encodePathSegment(cfg.username)
                + "/" + encodePathSegment(cfg.password)
                + "/" + streamId + "." + ext;
    }

    public static String buildApiUrl(Config cfg, String action) {
        if (cfg == null) return "";
        String base = normalizeServer(cfg.server);
        if (base == null) return "";
        StringBuilder sb = new StringBuilder();
        sb.append(base).append("/player_api.php?username=")
                .append(encodeQueryParam(cfg.username))
                .append("&password=")
                .append(encodeQueryParam(cfg.password));
        if (action != null && !action.isEmpty()) {
            sb.append("&action=").append(encodeQueryParam(action));
        }
        return sb.toString();
    }

    public static List<IptvChannel> fetchLiveChannels(Config cfg) throws IOException {
        return fetchLiveChannels(cfg, IptvStreamHelper.USER_AGENT_VLC);
    }

    public static List<IptvChannel> fetchLiveChannels(Config cfg, String userAgent) throws IOException {
        if (cfg == null) throw new IOException("Missing Xtream config");
        String base = normalizeServer(cfg.server);
        if (base == null) throw new IOException("Invalid Xtream server URL");
        if (cfg.username.isEmpty() || cfg.password.isEmpty()) {
            throw new IOException("Missing Xtream credentials");
        }
        String ua = (userAgent != null && !userAgent.trim().isEmpty())
                ? userAgent.trim() : IptvStreamHelper.USER_AGENT_VLC;

        Map<String, String> categories = new HashMap<>();
        try {
            String catJson = httpGetString(buildApiUrl(cfg, "get_live_categories"), ua);
            categories = parseLiveCategories(catJson);
        } catch (Exception ignored) {
            // Categories are optional; streams can still load without group names
        }

        String streamsJson = httpGetString(buildApiUrl(cfg, "get_live_streams"), ua);
        return parseLiveStreams(cfg, streamsJson, categories);
    }

    public static Map<String, String> parseLiveCategories(String json) {
        Map<String, String> map = new HashMap<>();
        if (json == null || json.trim().isEmpty()) return map;
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String id = optStringSafe(o, "category_id");
                String name = optStringSafe(o, "category_name");
                if (!id.isEmpty() && !name.isEmpty()) {
                    map.put(id, name);
                }
            }
        } catch (Exception ignored) {}
        return map;
    }

    public static List<IptvChannel> parseLiveStreams(
            Config cfg,
            String json,
            Map<String, String> categories) {
        List<IptvChannel> list = new ArrayList<>();
        if (cfg == null || json == null || json.trim().isEmpty()) return list;
        try {
            JSONArray arr = new JSONArray(json);
            int limit = Math.min(arr.length(), IptvM3uParser.MAX_CHANNELS);
            for (int i = 0; i < limit; i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                long streamId = o.optLong("stream_id", 0L);
                if (streamId <= 0L) {
                    String sidStr = optStringSafe(o, "stream_id");
                    try { streamId = Long.parseLong(sidStr); } catch (Exception ignored) {}
                }
                if (streamId <= 0L) continue;

                String name = optStringSafe(o, "name");
                if (name.isEmpty()) name = "CH " + (list.size() + 1);
                int num = o.optInt("num", 0);
                if (num <= 0) num = list.size() + 1;
                String catId = optStringSafe(o, "category_id");
                String group = (categories != null && categories.containsKey(catId))
                        ? categories.get(catId) : "";
                String icon = optStringSafe(o, "stream_icon");
                if (!IptvM3uParser.isAllowedStreamUrl(icon)) icon = "";

                String url = buildLiveUrl(cfg, streamId);
                if (!IptvM3uParser.isAllowedStreamUrl(url)) continue;

                list.add(new IptvChannel(
                        "xt:" + streamId,
                        num,
                        name,
                        url,
                        group,
                        icon,
                        "",
                        "",
                        streamId));
            }
        } catch (Exception ignored) {}
        return list;
    }

    static String httpGetString(String urlStr) throws IOException {
        return httpGetString(urlStr, IptvStreamHelper.USER_AGENT_VLC);
    }

    static String httpGetString(String urlStr, String userAgent) throws IOException {
        String current = urlStr;
        String ua = (userAgent != null && !userAgent.trim().isEmpty())
                ? userAgent.trim() : IptvStreamHelper.USER_AGENT_VLC;
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            if (!IptvM3uParser.isAllowedStreamUrl(current)) {
                throw new IOException("Disallowed URL scheme");
            }
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(current).openConnection();
                conn.setInstanceFollowRedirects(false);
                conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
                conn.setReadTimeout(READ_TIMEOUT_MS);
                conn.setRequestMethod("GET");
                conn.setRequestProperty("User-Agent", ua);
                int code = conn.getResponseCode();
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                    String loc = conn.getHeaderField("Location");
                    if (loc == null || loc.trim().isEmpty()) {
                        throw new IOException("Empty redirect");
                    }
                    URI resolved = URI.create(current).resolve(loc.trim());
                    current = resolved.toString();
                    continue;
                }
                if (code < 200 || code >= 300) {
                    throw new IOException("HTTP " + code);
                }
                InputStream in = conn.getInputStream();
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                byte[] buf = new byte[16384];
                int total = 0;
                int n;
                while ((n = in.read(buf)) != -1) {
                    total += n;
                    if (total > MAX_JSON_BYTES) {
                        throw new IOException("Response exceeds 15 MB cap");
                    }
                    baos.write(buf, 0, n);
                }
                return new String(baos.toByteArray(), "UTF-8");
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
        throw new IOException("Too many redirects");
    }

    private static String optStringSafe(JSONObject o, String key) {
        if (o == null || o.isNull(key)) return "";
        String v = o.optString(key, "");
        return (v != null && !"null".equalsIgnoreCase(v)) ? v.trim() : "";
    }

    private static Map<String, String> parseQueryParams(String query) {
        Map<String, String> map = new HashMap<>();
        String[] pairs = query.split("&");
        for (String pair : pairs) {
            int eq = pair.indexOf('=');
            if (eq > 0) {
                try {
                    String k = URLDecoder.decode(pair.substring(0, eq), "UTF-8").toLowerCase(Locale.US);
                    String v = URLDecoder.decode(pair.substring(eq + 1), "UTF-8");
                    map.put(k, v);
                } catch (Exception ignored) {}
            }
        }
        return map;
    }

    private static String encodeQueryParam(String s) {
        try {
            return URLEncoder.encode(s != null ? s : "", "UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    private static String encodePathSegment(String s) {
        try {
            return URLEncoder.encode(s != null ? s : "", "UTF-8").replace("+", "%20");
        } catch (Exception e) {
            return "";
        }
    }
}
