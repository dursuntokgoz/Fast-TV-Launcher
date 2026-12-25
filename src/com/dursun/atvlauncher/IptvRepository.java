package com.dursun.atvlauncher;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Private IPTV configuration, favorites, and atomic TSV channel store.
 * Uses a dedicated SharedPreferences file ("ftl_iptv_prefs_v1") so BackupRestoreManager
 * (which only exports "atv_launcher_prefs") never leaks Xtream passwords or M3U credentials.
 */
public final class IptvRepository {

    public static final int MODE_OFF = 0;
    public static final int MODE_M3U = 1;
    public static final int MODE_XTREAM = 2;

    static final String IPTV_PREFS_NAME = "ftl_iptv_prefs_v1";
    private static final String KEY_MODE = "iptv_mode";
    private static final String KEY_M3U_URL = "iptv_m3u_url";
    private static final String KEY_XT_SERVER = "iptv_xt_server";
    private static final String KEY_XT_USER = "iptv_xt_user";
    private static final String KEY_XT_PASS = "iptv_xt_pass";
    private static final String KEY_USE_HLS = "iptv_use_hls";
    private static final String KEY_LAST_SYNC_MS = "iptv_last_sync_ms";
    private static final String KEY_FAV_IDS = "iptv_fav_ids";
    private static final String KEY_PLAYER_ENGINE = "iptv_player_engine";
    private static final String KEY_UA_PROFILE = "iptv_ua_profile";

    private static final int CONNECT_TIMEOUT_MS = 10000;
    private static final int READ_TIMEOUT_MS = 20000;
    private static final int MAX_REDIRECTS = 5;

    public interface SyncCallback {
        void onSyncComplete(boolean ok, int channelCount, String errorMessage);
    }

    private static volatile IptvRepository instance;

    private final Context appCtx;
    private final SharedPreferences prefs;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private volatile List<IptvChannel> cachedChannels = Collections.emptyList();
    private volatile boolean diskLoaded = false;

    public static IptvRepository getInstance(Context ctx) {
        if (instance == null) {
            synchronized (IptvRepository.class) {
                if (instance == null) {
                    instance = new IptvRepository(ctx.getApplicationContext());
                }
            }
        }
        return instance;
    }

    private IptvRepository(Context appCtx) {
        this.appCtx = appCtx;
        this.prefs = appCtx.getSharedPreferences(IPTV_PREFS_NAME, Context.MODE_PRIVATE);
        preloadCacheAsync();
    }

    public void preloadCacheAsync() {
        executor.execute(new Runnable() {
            @Override
            public void run() {
                loadFromDiskIfNeeded();
            }
        });
    }

    public int getMode() {
        return prefs.getInt(KEY_MODE, MODE_OFF);
    }

    public String getM3uUrl() {
        return prefs.getString(KEY_M3U_URL, "");
    }

    public String getXtreamServer() {
        return prefs.getString(KEY_XT_SERVER, "");
    }

    public String getXtreamUsername() {
        return prefs.getString(KEY_XT_USER, "");
    }

    public boolean isUseHls() {
        return prefs.getBoolean(KEY_USE_HLS, true);
    }

    public long getLastSyncMs() {
        return prefs.getLong(KEY_LAST_SYNC_MS, 0L);
    }

    public void setUseHls(boolean useHls) {
        prefs.edit().putBoolean(KEY_USE_HLS, useHls).apply();
    }

    public int getPlayerEngine() {
        int val = prefs.getInt(KEY_PLAYER_ENGINE, IptvStreamHelper.ENGINE_EXOPLAYER);
        if (val < IptvStreamHelper.ENGINE_EXOPLAYER || val > IptvStreamHelper.ENGINE_EXTERNAL) {
            return IptvStreamHelper.ENGINE_EXOPLAYER;
        }
        return val;
    }

    public void setPlayerEngine(int engine) {
        int clamped = (engine >= IptvStreamHelper.ENGINE_EXOPLAYER && engine <= IptvStreamHelper.ENGINE_EXTERNAL)
                ? engine : IptvStreamHelper.ENGINE_EXOPLAYER;
        prefs.edit().putInt(KEY_PLAYER_ENGINE, clamped).apply();
    }

    public int getUserAgentProfile() {
        int val = prefs.getInt(KEY_UA_PROFILE, IptvStreamHelper.UA_VLC);
        if (val < IptvStreamHelper.UA_VLC || val > IptvStreamHelper.UA_LAVF) {
            return IptvStreamHelper.UA_VLC;
        }
        return val;
    }

    public void setUserAgentProfile(int profile) {
        int clamped = (profile >= IptvStreamHelper.UA_VLC && profile <= IptvStreamHelper.UA_LAVF)
                ? profile : IptvStreamHelper.UA_VLC;
        prefs.edit().putInt(KEY_UA_PROFILE, clamped).apply();
    }

    public void saveM3uConfig(String url) {
        prefs.edit()
                .putInt(KEY_MODE, MODE_M3U)
                .putString(KEY_M3U_URL, url != null ? url.trim() : "")
                .apply();
    }

    public void saveXtreamConfig(IptvXtreamClient.Config cfg) {
        if (cfg == null) return;
        prefs.edit()
                .putInt(KEY_MODE, MODE_XTREAM)
                .putString(KEY_XT_SERVER, cfg.server)
                .putString(KEY_XT_USER, cfg.username)
                .putString(KEY_XT_PASS, cfg.password)
                .putBoolean(KEY_USE_HLS, cfg.useHls)
                .apply();
    }

    /**
     * Returns a non-sensitive host label for display in Settings or Web Studio status
     * (NEVER includes password or query credentials).
     */
    public String getSafeServerHost() {
        int mode = getMode();
        if (mode == MODE_OFF) return "";
        String raw = (mode == MODE_XTREAM) ? getXtreamServer() : getM3uUrl();
        try {
            URI u = URI.create(raw);
            String host = u.getHost();
            if (host != null && !host.isEmpty()) {
                int port = u.getPort();
                return (port > 0) ? (host + ":" + port) : host;
            }
        } catch (Exception ignored) {}
        return mode == MODE_XTREAM ? "Xtream" : "M3U";
    }

    public List<IptvChannel> getChannelsSnapshot() {
        return cachedChannels;
    }

    public List<IptvChannel> getChannelsEnsuringLoaded() {
        loadFromDiskIfNeeded();
        return cachedChannels;
    }

    public int getChannelCount() {
        return cachedChannels.size();
    }

    public boolean isFavorite(String channelId) {
        if (channelId == null || channelId.isEmpty()) return false;
        Set<String> favs = prefs.getStringSet(KEY_FAV_IDS, null);
        return favs != null && favs.contains(channelId);
    }

    public boolean toggleFavorite(String channelId) {
        if (channelId == null || channelId.isEmpty()) return false;
        Set<String> prev = prefs.getStringSet(KEY_FAV_IDS, null);
        Set<String> next = (prev != null) ? new HashSet<>(prev) : new HashSet<String>();
        boolean added;
        if (next.contains(channelId)) {
            next.remove(channelId);
            added = false;
        } else {
            next.add(channelId);
            added = true;
        }
        prefs.edit().putStringSet(KEY_FAV_IDS, next).apply();
        return added;
    }

    public List<IptvChannel> getFavoriteOrTopChannels(int limit) {
        List<IptvChannel> all = cachedChannels;
        if (all.isEmpty() || limit <= 0) return Collections.emptyList();
        Set<String> favs = prefs.getStringSet(KEY_FAV_IDS, null);
        List<IptvChannel> out = new ArrayList<>();
        if (favs != null && !favs.isEmpty()) {
            for (IptvChannel ch : all) {
                if (favs.contains(ch.id)) {
                    out.add(ch);
                    if (out.size() >= limit) return out;
                }
            }
        }
        for (IptvChannel ch : all) {
            if (favs != null && favs.contains(ch.id)) continue;
            out.add(ch);
            if (out.size() >= limit) break;
        }
        return out;
    }

    public List<String> getCategories() {
        LinkedHashSet<String> cats = new LinkedHashSet<>();
        for (IptvChannel ch : cachedChannels) {
            if (ch.group != null && !ch.group.isEmpty()) {
                cats.add(ch.group);
            }
        }
        return new ArrayList<>(cats);
    }

    public List<IptvChannel> getChannelsByCategory(String category, boolean favoritesOnly, String query) {
        List<IptvChannel> all = cachedChannels;
        if (all.isEmpty()) return Collections.emptyList();
        Set<String> favs = favoritesOnly ? prefs.getStringSet(KEY_FAV_IDS, null) : null;
        String q = (query != null) ? query.trim().toLowerCase(Locale.US) : "";
        List<IptvChannel> out = new ArrayList<>();
        for (IptvChannel ch : all) {
            if (favoritesOnly && (favs == null || !favs.contains(ch.id))) {
                continue;
            }
            if (category != null && !category.isEmpty() && !category.equals(ch.group)) {
                continue;
            }
            if (!q.isEmpty()) {
                String n = ch.name.toLowerCase(Locale.US);
                String g = ch.group.toLowerCase(Locale.US);
                if (!n.contains(q) && !g.contains(q)) {
                    continue;
                }
            }
            out.add(ch);
        }
        return out;
    }

    public int findChannelIndex(String channelId) {
        if (channelId == null || channelId.isEmpty()) return 0;
        List<IptvChannel> all = cachedChannels;
        for (int i = 0; i < all.size(); i++) {
            if (channelId.equals(all.get(i).id)) return i;
        }
        return 0;
    }

    public void clearAll() {
        prefs.edit()
                .putInt(KEY_MODE, MODE_OFF)
                .remove(KEY_M3U_URL)
                .remove(KEY_XT_SERVER)
                .remove(KEY_XT_USER)
                .remove(KEY_XT_PASS)
                .remove(KEY_LAST_SYNC_MS)
                .remove(KEY_FAV_IDS)
                .apply();
        cachedChannels = Collections.emptyList();
        diskLoaded = true;
        executor.execute(new Runnable() {
            @Override
            public void run() {
                File f = getChannelsFile();
                if (f.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    f.delete();
                }
            }
        });
    }

    public void syncAsync(final SyncCallback callback) {
        executor.execute(new Runnable() {
            @Override
            public void run() {
                String err = null;
                int count = 0;
                boolean ok = false;
                try {
                    count = syncBlocking();
                    ok = true;
                } catch (Exception e) {
                    err = (e.getMessage() != null && !e.getMessage().isEmpty())
                            ? e.getMessage() : "Sync error";
                }
                final boolean fOk = ok;
                final int fCount = count;
                final String fErr = err;
                if (callback != null) {
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onSyncComplete(fOk, fCount, fErr);
                        }
                    });
                }
            }
        });
    }

    /**
     * Synchronizes channels from the configured M3U or Xtream source on the caller thread.
     * Must only be called from a background thread.
     */
    public int syncBlocking() throws IOException {
        int mode = getMode();
        if (mode == MODE_OFF) {
            cachedChannels = Collections.emptyList();
            diskLoaded = true;
            return 0;
        }

        String ua = IptvStreamHelper.getUserAgentForProfile(getUserAgentProfile());
        List<IptvChannel> fetched;
        if (mode == MODE_M3U) {
            String url = getM3uUrl();
            if (!IptvM3uParser.isAllowedStreamUrl(url)) {
                throw new IOException("Invalid M3U URL");
            }
            fetched = downloadAndParseM3u(url, ua);
        } else if (mode == MODE_XTREAM) {
            IptvXtreamClient.Config cfg = new IptvXtreamClient.Config(
                    prefs.getString(KEY_XT_SERVER, ""),
                    prefs.getString(KEY_XT_USER, ""),
                    prefs.getString(KEY_XT_PASS, ""),
                    prefs.getBoolean(KEY_USE_HLS, true));
            fetched = IptvXtreamClient.fetchLiveChannels(cfg, ua);
        } else {
            fetched = Collections.emptyList();
        }

        List<IptvChannel> immutable = Collections.unmodifiableList(new ArrayList<>(fetched));
        saveChannelsAtomically(immutable);
        cachedChannels = immutable;
        diskLoaded = true;
        prefs.edit().putLong(KEY_LAST_SYNC_MS, System.currentTimeMillis()).apply();
        return immutable.size();
    }

    private List<IptvChannel> downloadAndParseM3u(String urlStr, String userAgent) throws IOException {
        String current = urlStr;
        String ua = (userAgent != null && !userAgent.trim().isEmpty())
                ? userAgent.trim() : IptvStreamHelper.USER_AGENT_VLC;
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            if (!IptvM3uParser.isAllowedStreamUrl(current)) {
                throw new IOException("Disallowed redirect URL");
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
                    current = URI.create(current).resolve(loc.trim()).toString();
                    continue;
                }
                if (code < 200 || code >= 300) {
                    throw new IOException("HTTP " + code);
                }
                InputStream in = conn.getInputStream();
                try {
                    return IptvM3uParser.parse(in);
                } finally {
                    try { in.close(); } catch (Exception ignored) {}
                }
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
        throw new IOException("Too many redirects");
    }

    private File getChannelsFile() {
        File dir = new File(appCtx.getFilesDir(), "iptv");
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return new File(dir, "channels_v1.tsv");
    }

    private synchronized void loadFromDiskIfNeeded() {
        if (diskLoaded) return;
        File f = getChannelsFile();
        if (!f.exists()) {
            cachedChannels = Collections.emptyList();
            diskLoaded = true;
            return;
        }
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(new FileInputStream(f), "UTF-8"), 16384)) {
            List<IptvChannel> loaded = parseChannelsFromTsv(br);
            cachedChannels = Collections.unmodifiableList(loaded);
        } catch (Exception ignored) {
            cachedChannels = Collections.emptyList();
        }
        diskLoaded = true;
    }

    private void saveChannelsAtomically(List<IptvChannel> channels) throws IOException {
        File target = getChannelsFile();
        File tmp = new File(target.getParentFile(), "channels_v1.tsv.tmp");
        FileOutputStream fos = null;
        try {
            fos = new FileOutputStream(tmp);
            OutputStreamWriter writer = new OutputStreamWriter(fos, "UTF-8");
            writer.write(serializeChannelsToTsv(channels));
            writer.flush();
            fos.getFD().sync();
            writer.close();
            fos = null;
            if (!tmp.renameTo(target)) {
                if (target.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    target.delete();
                }
                if (!tmp.renameTo(target)) {
                    throw new IOException("Atomic rename failed");
                }
            }
        } finally {
            if (fos != null) {
                try { fos.close(); } catch (Exception ignored) {}
            }
        }
    }

    static String serializeChannelsToTsv(List<IptvChannel> channels) {
        StringBuilder sb = new StringBuilder();
        if (channels == null) return "";
        for (IptvChannel ch : channels) {
            sb.append(escapeTsvField(ch.id)).append('\t')
                    .append(ch.number).append('\t')
                    .append(escapeTsvField(ch.name)).append('\t')
                    .append(escapeTsvField(ch.url)).append('\t')
                    .append(escapeTsvField(ch.group)).append('\t')
                    .append(escapeTsvField(ch.logoUrl)).append('\t')
                    .append(escapeTsvField(ch.userAgent)).append('\t')
                    .append(escapeTsvField(ch.referer)).append('\t')
                    .append(ch.streamId).append('\n');
        }
        return sb.toString();
    }

    static List<IptvChannel> parseChannelsFromTsv(BufferedReader reader) throws IOException {
        List<IptvChannel> out = new ArrayList<>();
        if (reader == null) return out;
        String line;
        while ((line = reader.readLine()) != null) {
            if (line.isEmpty()) continue;
            String[] cols = line.split("\t", -1);
            if (cols.length < 9) continue;
            String id = unescapeTsvField(cols[0]);
            int num = 0;
            try { num = Integer.parseInt(cols[1]); } catch (Exception ignored) {}
            String name = unescapeTsvField(cols[2]);
            String url = unescapeTsvField(cols[3]);
            if (!IptvM3uParser.isAllowedStreamUrl(url)) continue;
            String group = unescapeTsvField(cols[4]);
            String logo = unescapeTsvField(cols[5]);
            String ua = unescapeTsvField(cols[6]);
            String ref = unescapeTsvField(cols[7]);
            long sid = 0L;
            try { sid = Long.parseLong(cols[8]); } catch (Exception ignored) {}
            out.add(new IptvChannel(id, num, name, url, group, logo, ua, ref, sid));
            if (out.size() >= IptvM3uParser.MAX_CHANNELS) break;
        }
        return out;
    }

    static String escapeTsvField(String s) {
        if (s == null || s.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\') sb.append("\\\\");
            else if (c == '\t') sb.append("\\t");
            else if (c == '\n') sb.append("\\n");
            else if (c == '\r') sb.append("\\r");
            else sb.append(c);
        }
        return sb.toString();
    }

    static String unescapeTsvField(String s) {
        if (s == null || s.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char next = s.charAt(i + 1);
                if (next == '\\') { sb.append('\\'); i++; continue; }
                if (next == 't') { sb.append('\t'); i++; continue; }
                if (next == 'n') { sb.append('\n'); i++; continue; }
                if (next == 'r') { sb.append('\r'); i++; continue; }
            }
            sb.append(c);
        }
        return sb.toString();
    }
}
