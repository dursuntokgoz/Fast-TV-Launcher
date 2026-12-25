package com.dursun.atvlauncher;

import java.net.URI;
import java.util.Locale;

/**
 * Pure Java 8 IPTV stream utilities: User-Agent profiles, HLS/MPEG-TS/DASH format
 * detection, automatic alternate-format URL derivation, diagnostic classification,
 * and external player header formatting.
 */
public final class IptvStreamHelper {

    public static final int ENGINE_EXOPLAYER = 0;
    public static final int ENGINE_MEDIAPLAYER = 1;
    public static final int ENGINE_EXTERNAL = 2;

    public static final int UA_VLC = 0;
    public static final int UA_SMARTERS = 1;
    public static final int UA_CHROME_TV = 2;
    public static final int UA_LAVF = 3;

    public static final int FORMAT_UNKNOWN = 0;
    public static final int FORMAT_HLS = 1;
    public static final int FORMAT_TS = 2;
    public static final int FORMAT_DASH = 3;

    public static final String USER_AGENT_VLC = "VLC/3.0.20 LibVLC/3.0.20";
    public static final String USER_AGENT_SMARTERS = "IPTVSmartersPro";
    public static final String USER_AGENT_CHROME_TV =
            "Mozilla/5.0 (Linux; Android 12; Android TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36";
    public static final String USER_AGENT_LAVF = "Lavf/60.16.100";

    /** Well-known Android TV video players that accept HTTP stream URLs & headers. */
    public static final String[] KNOWN_EXTERNAL_PLAYERS = new String[] {
            "org.videolan.vlc",
            "com.mxtech.videoplayer.ad",
            "com.mxtech.videoplayer.pro",
            "org.courville.nova",
            "com.brouken.player",
            "org.xbmc.kodi"
    };

    private IptvStreamHelper() {}

    public static String getUserAgentForProfile(int profile) {
        switch (profile) {
            case UA_SMARTERS:
                return USER_AGENT_SMARTERS;
            case UA_CHROME_TV:
                return USER_AGENT_CHROME_TV;
            case UA_LAVF:
                return USER_AGENT_LAVF;
            case UA_VLC:
            default:
                return USER_AGENT_VLC;
        }
    }

    public static String getUserAgentProfileLabel(int profile) {
        switch (profile) {
            case UA_SMARTERS:
                return "IPTV Smarters";
            case UA_CHROME_TV:
                return "Chrome TV";
            case UA_LAVF:
                return "FFmpeg / Lavf";
            case UA_VLC:
            default:
                return "VLC (3.0)";
        }
    }

    /**
     * Resolves the effective User-Agent: per-channel M3U (#EXTVLCOPT / #KODIPROP) always wins;
     * otherwise falls back to the selected compatible profile (default: VLC).
     */
    public static String resolveUserAgent(String channelUserAgent, int profile) {
        if (channelUserAgent != null && !channelUserAgent.trim().isEmpty()) {
            return channelUserAgent.trim();
        }
        return getUserAgentForProfile(profile);
    }

    /**
     * Infers the stream container/protocol format from URL path & query hints.
     */
    public static int detectStreamFormat(String url) {
        if (url == null || url.trim().isEmpty()) return FORMAT_UNKNOWN;
        String lower = url.trim().toLowerCase(Locale.US);
        String path = extractPathLower(lower);
        String query = extractQueryLower(lower);

        if (path.endsWith(".m3u8") || path.contains(".m3u8")
                || query.contains("output=m3u8") || query.contains("output=hls")
                || query.contains("type=m3u8")) {
            return FORMAT_HLS;
        }
        if (path.endsWith(".mpd") || path.contains(".mpd")) {
            return FORMAT_DASH;
        }
        if (path.endsWith(".ts") || path.endsWith(".m2ts") || path.contains(".ts?")
                || query.contains("output=ts") || query.contains("output=mpegts")) {
            return FORMAT_TS;
        }
        // Extensionless Xtream Codes live URLs: /live/<user>/<pass>/<numericId>
        // or short form /<user>/<pass>/<numericId>
        if (looksLikeExtensionlessXtreamLive(path)) {
            return FORMAT_TS;
        }
        return FORMAT_UNKNOWN;
    }

    public static String formatBadgeLabel(String url) {
        int fmt = detectStreamFormat(url);
        if (fmt == FORMAT_HLS) return "HLS";
        if (fmt == FORMAT_TS) return "TS";
        if (fmt == FORMAT_DASH) return "DASH";
        return "LIVE";
    }

    /**
     * Derives an alternate-format fallback URL when the primary URL fails:
     * - .m3u8 <-> .ts
     * - extensionless Xtream (/live/u/p/12345) -> .m3u8
     * - query output=m3u8/hls <-> output=ts/mpegts
     * Returns null if no safe alternate URL can be constructed.
     */
    public static String buildAlternateFormatUrl(String url) {
        if (!IptvM3uParser.isAllowedStreamUrl(url)) return null;
        String trimmed = url.trim();
        int qIdx = trimmed.indexOf('?');
        String base = (qIdx >= 0) ? trimmed.substring(0, qIdx) : trimmed;
        String query = (qIdx >= 0) ? trimmed.substring(qIdx) : "";
        String lowerBase = base.toLowerCase(Locale.US);

        String candidate = null;
        if (lowerBase.endsWith(".m3u8")) {
            candidate = base.substring(0, base.length() - 5) + ".ts" + query;
        } else if (lowerBase.endsWith(".ts")) {
            candidate = base.substring(0, base.length() - 3) + ".m3u8" + query;
        } else if (!query.isEmpty()) {
            String lowerQ = query.toLowerCase(Locale.US);
            if (lowerQ.contains("output=m3u8")) {
                candidate = base + replaceIgnoreCase(query, "output=m3u8", "output=ts");
            } else if (lowerQ.contains("output=hls")) {
                candidate = base + replaceIgnoreCase(query, "output=hls", "output=ts");
            } else if (lowerQ.contains("output=mpegts")) {
                candidate = base + replaceIgnoreCase(query, "output=mpegts", "output=m3u8");
            } else if (lowerQ.contains("output=ts")) {
                candidate = base + replaceIgnoreCase(query, "output=ts", "output=m3u8");
            }
        } else {
            String path = extractPathLower(lowerBase);
            if (looksLikeExtensionlessXtreamLive(path)) {
                candidate = base + ".m3u8";
            }
        }

        if (candidate == null || candidate.equals(trimmed)) return null;
        return IptvM3uParser.isAllowedStreamUrl(candidate) ? candidate : null;
    }

    /**
     * Builds the flat key-value String[] header array expected by MX Player, Nova,
     * and Android external player Intents.
     */
    public static String[] buildExternalHeadersArray(String userAgent, String referer) {
        boolean hasUa = userAgent != null && !userAgent.trim().isEmpty();
        boolean hasRef = referer != null && !referer.trim().isEmpty();
        if (hasUa && hasRef) {
            return new String[] {"User-Agent", userAgent.trim(), "Referer", referer.trim()};
        }
        if (hasUa) {
            return new String[] {"User-Agent", userAgent.trim()};
        }
        if (hasRef) {
            return new String[] {"Referer", referer.trim()};
        }
        return new String[0];
    }

    /**
     * Produces a short, user-facing localized diagnostic string explaining why playback failed.
     */
    public static String buildDiagnosticMessage(
            int lang,
            int httpStatus,
            boolean isTimeout,
            boolean isCodecError,
            boolean isTlsError,
            boolean isSourceError,
            String rawCode) {
        if (httpStatus == 401 || httpStatus == 403) {
            return L10n.tForLang(lang, "iptv_err_auth") + " (HTTP " + httpStatus + ")";
        }
        if (httpStatus == 404 || httpStatus == 410) {
            return L10n.tForLang(lang, "iptv_err_not_found") + " (HTTP " + httpStatus + ")";
        }
        if (httpStatus >= 500 && httpStatus < 600) {
            return L10n.tForLang(lang, "iptv_err_server") + " (HTTP " + httpStatus + ")";
        }
        if (httpStatus > 0) {
            return L10n.tForLang(lang, "iptv_stream_error") + " (HTTP " + httpStatus + ")";
        }
        if (isTlsError) {
            return L10n.tForLang(lang, "iptv_err_tls");
        }
        if (isTimeout) {
            return L10n.tForLang(lang, "iptv_err_timeout");
        }
        if (isCodecError) {
            return L10n.tForLang(lang, "iptv_err_codec");
        }
        if (isSourceError) {
            return L10n.tForLang(lang, "iptv_err_source")
                    + ((rawCode != null && !rawCode.isEmpty()) ? (" (" + rawCode + ")") : "");
        }
        String base = L10n.tForLang(lang, "iptv_stream_error");
        return (rawCode != null && !rawCode.isEmpty()) ? (base + " (" + rawCode + ")") : base;
    }

    private static boolean looksLikeExtensionlessXtreamLive(String pathLower) {
        if (pathLower == null || pathLower.isEmpty()) return false;
        String[] segs = pathLower.split("/");
        // Collect non-empty segments
        int count = 0;
        String last = "";
        String first = "";
        for (String s : segs) {
            if (s.isEmpty()) continue;
            if (count == 0) first = s;
            last = s;
            count++;
        }
        if (last.isEmpty() || last.contains(".")) return false;
        if (!isAllDigits(last)) return false;
        // Standard Xtream: /live/user/pass/12345 (4 segs) or /user/pass/12345 (3 segs)
        return (count == 4 && "live".equals(first)) || count == 3;
    }

    private static boolean isAllDigits(String s) {
        if (s == null || s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    private static String extractPathLower(String lowerUrl) {
        try {
            URI u = URI.create(lowerUrl);
            String p = u.getPath();
            return (p != null) ? p : "";
        } catch (Exception ignored) {
            int q = lowerUrl.indexOf('?');
            return (q >= 0) ? lowerUrl.substring(0, q) : lowerUrl;
        }
    }

    private static String extractQueryLower(String lowerUrl) {
        int q = lowerUrl.indexOf('?');
        return (q >= 0 && q + 1 < lowerUrl.length()) ? lowerUrl.substring(q + 1) : "";
    }

    private static String replaceIgnoreCase(String input, String targetLower, String replacement) {
        String lower = input.toLowerCase(Locale.US);
        int idx = lower.indexOf(targetLower);
        if (idx < 0) return input;
        return input.substring(0, idx) + replacement + input.substring(idx + targetLower.length());
    }
}
