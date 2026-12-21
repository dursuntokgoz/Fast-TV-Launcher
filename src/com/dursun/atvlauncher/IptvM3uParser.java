package com.dursun.atvlauncher;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Memory-bounded, line-by-line M3U / M3U8 playlist parser in pure Java 8.
 * Supports UTF-8 BOM stripping, #EXTINF attributes (tvg-id, tvg-name, tvg-logo,
 * group-title, tvg-chno), #EXTGRP, #EXTVLCOPT (http-user-agent, http-referrer/referer),
 * and #KODIPROP stream_headers. Strictly validates http:// and https:// URLs only.
 */
public final class IptvM3uParser {

    public static final int MAX_M3U_BYTES = 15 * 1024 * 1024; // 15 MB
    public static final int MAX_CHANNELS = 5000;

    private IptvM3uParser() {}

    public static boolean isAllowedStreamUrl(String raw) {
        if (raw == null) return false;
        String s = raw.trim();
        if (s.isEmpty() || s.length() > 2048) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c <= 0x1F || c == 0x7F || c == ' ') {
                return false;
            }
        }
        String lower = s.toLowerCase(Locale.US);
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            return false;
        }
        try {
            URI uri = URI.create(s);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (scheme == null || host == null || host.trim().isEmpty()) {
                return false;
            }
            String sl = scheme.toLowerCase(Locale.US);
            return "http".equals(sl) || "https".equals(sl);
        } catch (Exception ignored) {
            return false;
        }
    }

    public static List<IptvChannel> parseString(String content) throws IOException {
        if (content == null || content.isEmpty()) {
            return new ArrayList<>();
        }
        byte[] bytes = content.getBytes("UTF-8");
        return parse(new ByteArrayInputStream(bytes), MAX_M3U_BYTES, MAX_CHANNELS);
    }

    public static List<IptvChannel> parse(InputStream in) throws IOException {
        return parse(in, MAX_M3U_BYTES, MAX_CHANNELS);
    }

    public static List<IptvChannel> parse(InputStream in, int maxBytes, int maxChannels) throws IOException {
        List<IptvChannel> result = new ArrayList<>();
        if (in == null || maxChannels <= 0) return result;

        BoundedInputStream bounded = new BoundedInputStream(in, maxBytes);
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(bounded, "UTF-8"), 16384)) {
            parseLines(reader, maxChannels, result);
        }
        return result;
    }

    private static void parseLines(BufferedReader reader, int maxChannels, List<IptvChannel> result) throws IOException {

        boolean firstLine = true;
        String pendingTvgId = "";
        String pendingTvgName = "";
        String pendingLogo = "";
        String pendingGroup = "";
        String pendingName = "";
        int pendingChno = 0;
        String pendingUserAgent = "";
        String pendingReferer = "";
        boolean hasExtinf = false;

        String line;
        while ((line = reader.readLine()) != null) {
            if (firstLine) {
                firstLine = false;
                if (line.length() > 0 && line.charAt(0) == '\uFEFF') {
                    line = line.substring(1);
                }
            }
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;

            if (trimmed.startsWith("#")) {
                if (trimmed.startsWith("#EXTINF:")) {
                    pendingTvgId = "";
                    pendingTvgName = "";
                    pendingLogo = "";
                    pendingGroup = "";
                    pendingName = "";
                    pendingChno = 0;
                    pendingUserAgent = "";
                    pendingReferer = "";
                    hasExtinf = true;

                    String meta = trimmed.substring(8);
                    int commaIdx = findLastCommaOutsideQuotes(meta);
                    String attrPart = (commaIdx >= 0) ? meta.substring(0, commaIdx) : meta;
                    if (commaIdx >= 0 && commaIdx + 1 < meta.length()) {
                        pendingName = meta.substring(commaIdx + 1).trim();
                    }

                    Map<String, String> attrs = parseAttributes(attrPart);
                    pendingTvgId = safeAttr(attrs, "tvg-id");
                    pendingTvgName = safeAttr(attrs, "tvg-name");
                    pendingLogo = safeAttr(attrs, "tvg-logo");
                    pendingGroup = safeAttr(attrs, "group-title");
                    String chnoStr = safeAttr(attrs, "tvg-chno");
                    if (!chnoStr.isEmpty()) {
                        pendingChno = parsePositiveInt(chnoStr);
                    }
                    if (pendingName.isEmpty() && !pendingTvgName.isEmpty()) {
                        pendingName = pendingTvgName;
                    }
                } else if (trimmed.startsWith("#EXTGRP:")) {
                    String grp = trimmed.substring(8).trim();
                    if (!grp.isEmpty()) {
                        pendingGroup = grp;
                    }
                } else if (trimmed.startsWith("#EXTVLCOPT:")) {
                    String opt = trimmed.substring(11).trim();
                    int eq = opt.indexOf('=');
                    if (eq > 0) {
                        String key = opt.substring(0, eq).trim().toLowerCase(Locale.US);
                        String val = opt.substring(eq + 1).trim();
                        if ("http-user-agent".equals(key)) {
                            pendingUserAgent = val;
                        } else if ("http-referrer".equals(key) || "http-referer".equals(key)) {
                            pendingReferer = val;
                        }
                    }
                } else if (trimmed.startsWith("#KODIPROP:")) {
                    String prop = trimmed.substring(10).trim();
                    int eq = prop.indexOf('=');
                    if (eq > 0) {
                        String key = prop.substring(0, eq).trim().toLowerCase(Locale.US);
                        String val = prop.substring(eq + 1).trim();
                        if (key.contains("stream_headers")) {
                            String[] parts = val.split("&");
                            for (String p : parts) {
                                int peq = p.indexOf('=');
                                if (peq > 0) {
                                    String hk = p.substring(0, peq).trim().toLowerCase(Locale.US);
                                    String hv = p.substring(peq + 1).trim();
                                    if ("user-agent".equals(hk) && !hv.isEmpty()) {
                                        pendingUserAgent = hv;
                                    } else if (("referer".equals(hk) || "referrer".equals(hk)) && !hv.isEmpty()) {
                                        pendingReferer = hv;
                                    }
                                }
                            }
                        }
                    }
                }
                continue;
            }

            // Stream URL line
            if (isAllowedStreamUrl(trimmed)) {
                int num = (pendingChno > 0) ? pendingChno : (result.size() + 1);
                String name = !pendingName.isEmpty()
                        ? pendingName
                        : (!pendingTvgName.isEmpty() ? pendingTvgName : ("CH " + num));
                String stableId = !pendingTvgId.isEmpty()
                        ? ("id:" + pendingTvgId)
                        : ("url:" + sha1Hex(trimmed));
                String safeLogo = isAllowedStreamUrl(pendingLogo) ? pendingLogo : "";

                result.add(new IptvChannel(
                        stableId,
                        num,
                        name,
                        trimmed,
                        pendingGroup,
                        safeLogo,
                        pendingUserAgent,
                        pendingReferer,
                        0L));

                if (result.size() >= maxChannels) {
                    break;
                }
            }

            // Reset per-entry state after URL line (whether valid or rejected)
            if (hasExtinf || !pendingGroup.isEmpty() || !pendingUserAgent.isEmpty() || !pendingReferer.isEmpty()) {
                pendingTvgId = "";
                pendingTvgName = "";
                pendingLogo = "";
                pendingGroup = "";
                pendingName = "";
                pendingChno = 0;
                pendingUserAgent = "";
                pendingReferer = "";
                hasExtinf = false;
            }
        }
    }

    private static int findLastCommaOutsideQuotes(String s) {
        boolean inQuotes = false;
        int lastComma = -1;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"') {
                inQuotes = !inQuotes;
            } else if (c == ',' && !inQuotes) {
                lastComma = i;
            }
        }
        return lastComma;
    }

    private static Map<String, String> parseAttributes(String s) {
        Map<String, String> map = new HashMap<>();
        int len = s.length();
        int i = 0;
        while (i < len) {
            while (i < len && (s.charAt(i) == ' ' || s.charAt(i) == '\t' || s.charAt(i) == ',')) {
                i++;
            }
            if (i >= len) break;
            int keyStart = i;
            while (i < len && s.charAt(i) != '=' && s.charAt(i) != ' ' && s.charAt(i) != '\t') {
                i++;
            }
            String key = s.substring(keyStart, i).trim().toLowerCase(Locale.US);
            if (i >= len || s.charAt(i) != '=') {
                continue;
            }
            i++; // skip '='
            String val;
            if (i < len && s.charAt(i) == '"') {
                i++; // skip opening quote
                int valStart = i;
                while (i < len && s.charAt(i) != '"') {
                    i++;
                }
                val = s.substring(valStart, i).trim();
                if (i < len && s.charAt(i) == '"') i++;
            } else {
                int valStart = i;
                while (i < len && s.charAt(i) != ' ' && s.charAt(i) != '\t') {
                    i++;
                }
                val = s.substring(valStart, i).trim();
            }
            if (!key.isEmpty()) {
                map.put(key, val);
            }
        }
        return map;
    }

    private static String safeAttr(Map<String, String> attrs, String key) {
        String v = attrs.get(key);
        return (v != null) ? v.trim() : "";
    }

    private static int parsePositiveInt(String s) {
        try {
            int n = Integer.parseInt(s.trim());
            return n > 0 ? n : 0;
        } catch (Exception ignored) {
            return 0;
        }
    }

    static String sha1Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] digest = md.digest(input.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16));
                sb.append(Character.forDigit(b & 0xF, 16));
            }
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(input.hashCode());
        }
    }

    private static final class BoundedInputStream extends InputStream {
        private final InputStream delegate;
        private int remaining;

        BoundedInputStream(InputStream delegate, int maxBytes) {
            this.delegate = delegate;
            this.remaining = Math.max(0, maxBytes);
        }

        @Override
        public int read() throws IOException {
            if (remaining <= 0) return -1;
            int b = delegate.read();
            if (b >= 0) remaining--;
            return b;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            if (remaining <= 0) return -1;
            int toRead = Math.min(len, remaining);
            int n = delegate.read(b, off, toRead);
            if (n > 0) remaining -= n;
            return n;
        }

        @Override
        public void close() throws IOException {
            delegate.close();
        }
    }
}
