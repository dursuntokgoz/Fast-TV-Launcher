package com.dursun.atvlauncher;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Language-aware (L10n: TR / EN / DE) normalizer for untranslated OEM/system app names
 * and technical CamelCase / snake_case identifiers.
 *
 * Always yields to user-customized labels in TileCustomizationStore.
 */
public final class LabelNormalizer {

    // Normalized lowercase key (spaces/underscores/hyphens stripped) -> { TR, EN, DE }
    private static final Map<String, String[]> KNOWN_SYSTEM_LABELS = new HashMap<>();

    // Brand names that must never be CamelCase-split
    private static final Set<String> PRESERVE_BRANDS = new HashSet<>();

    private static final String[] TECHNICAL_CAMEL_SUFFIXES = {
            "Manager", "Center", "Centre", "Browser", "Explorer", "Settings",
            "Player", "Tuner", "Service", "Wizard", "Updater", "Installer",
            "Launcher", "Control", "Input", "Inputs", "Guide", "Channels",
            "Receiver", "Casting", "Mirror", "Storage", "System", "Monitor"
    };

    static {
        // Generic Android Settings vs TV Settings (note: "Sistem Ayarları" avoids matching "TV Ayarlar" substring)
        put("settings", "Sistem Ayarları", "Settings", "Einstellungen");
        put("systemsettings", "Sistem Ayarları", "System Settings", "Systemeinstellungen");
        put("androidsettings", "Sistem Ayarları", "Android Settings", "Android-Einstellungen");
        put("devicesettings", "Cihaz Ayarları", "Device Settings", "Geräteeinstellungen");
        put("tvsettings", "TV Ayarları", "TV Settings", "TV-Einstellungen");

        // Live TV & Tuner
        put("livetv", "Canlı TV", "Live TV", "Live-TV");
        put("livechannels", "Canlı Kanallar", "Live Channels", "Live-Kanäle");
        put("playtv", "Canlı TV", "Live TV", "Live-TV");
        put("tvcenter", "TV Merkezi", "TV Center", "TV-Zentrale");
        put("tvguide", "TV Rehberi", "TV Guide", "TV-Programm");

        // File & Media browsers
        put("filemanager", "Dosya Yöneticisi", "File Manager", "Dateimanager");
        put("fileexplorer", "Dosya Gezgini", "File Explorer", "Datei-Explorer");
        put("contentexplorer", "İçerik Gezgini", "Content Explorer", "Inhalts-Explorer");
        put("mediacenter", "Medya Merkezi", "Media Center", "Medienzentrum");
        put("mediabrowser", "Medya Tarayıcı", "Media Browser", "Medienbrowser");
        put("mediaplayer", "Medya Oynatıcı", "Media Player", "Mediaplayer");
        put("usbmedia", "USB Medya", "USB Media", "USB-Medien");

        // Common untranslated OEM system tools
        put("appinstaller", "Uygulama Yükleyici", "App Installer", "App-Installer");
        put("systemupdate", "Sistem Güncelleme", "System Update", "Systemupdate");
        put("softwareupdate", "Yazılım Güncelleme", "Software Update", "Softwareupdate");
        put("screenmirroring", "Ekran Yansıtma", "Screen Mirroring", "Bildschirmspiegelung");
        put("networksettings", "Ağ Ayarları", "Network Settings", "Netzwerkeinstellungen");

        // Preserve brand casing
        PRESERVE_BRANDS.add("youtube");
        PRESERVE_BRANDS.add("smarttube");
        PRESERVE_BRANDS.add("cloudstream");
        PRESERVE_BRANDS.add("webview");
        PRESERVE_BRANDS.add("airplay");
        PRESERVE_BRANDS.add("whatsapp");
        PRESERVE_BRANDS.add("tiktok");
        PRESERVE_BRANDS.add("soundcloud");
        PRESERVE_BRANDS.add("playstation");
        PRESERVE_BRANDS.add("onedrive");
        PRESERVE_BRANDS.add("powerpoint");
        PRESERVE_BRANDS.add("quickstep");
        PRESERVE_BRANDS.add("iptvbox");
        PRESERVE_BRANDS.add("stremio");
        PRESERVE_BRANDS.add("kodi");
        PRESERVE_BRANDS.add("plex");
    }

    private static void put(String compactKey, String tr, String en, String de) {
        KNOWN_SYSTEM_LABELS.put(compactKey, new String[]{tr, en, de});
    }

    private LabelNormalizer() {}

    public static String normalize(
            String rawLabel,
            String pkg,
            boolean isSystemApp,
            UiPreferences uiPrefs) {
        if (rawLabel == null || rawLabel.trim().isEmpty()) {
            return rawLabel;
        }
        String trimmed = rawLabel.trim();
        int lang = L10n.resolveEffectiveLang(uiPrefs);

        String pkgLower = (pkg != null) ? pkg.toLowerCase(Locale.US) : "";

        // Raw package-name cleanup (e.g. "com.vendor.mediacenter" or "org.droidtv.tv_guide")
        if (looksLikeRawPackageName(trimmed, pkg)) {
            int lastDot = trimmed.lastIndexOf('.');
            if (lastDot >= 0 && lastDot < trimmed.length() - 1) {
                trimmed = trimmed.substring(lastDot + 1);
            }
        }

        String compact = compactKey(trimmed);

        // Dedicated TV Settings packages whose raw label is just "Settings" -> "TV Ayarları" / "TV Settings" / "TV-Einstellungen"
        if ("settings".equals(compact) && isDedicatedTvSettingsPkg(pkgLower)) {
            return pick(KNOWN_SYSTEM_LABELS.get("tvsettings"), lang, trimmed);
        }

        // Known untranslated OEM/system app label lookup
        String[] localized = KNOWN_SYSTEM_LABELS.get(compact);
        if (localized != null && (isSystemApp || isKnownOemSettingsOrMediaPkg(pkgLower, compact))) {
            return pick(localized, lang, trimmed);
        }

        // Technical snake_case cleanup (e.g. "tv_guide" -> "TV Guide", "media_center" -> "Media Center")
        if (trimmed.contains("_") && !trimmed.contains(" ")) {
            String spaced = humanizeSnakeCase(trimmed);
            String spacedCompact = compactKey(spaced);
            String[] afterSnake = KNOWN_SYSTEM_LABELS.get(spacedCompact);
            if (afterSnake != null) {
                return pick(afterSnake, lang, spaced);
            }
            return spaced;
        }

        // Technical CamelCase splitting (e.g. "MediaBrowser" -> "Media Browser", "TVBrowser" -> "TV Browser")
        if (!trimmed.contains(" ") && shouldSplitCamelCase(trimmed, isSystemApp)) {
            return splitCamelCase(trimmed);
        }

        // If extracted from a raw lowercase package tail (e.g. "com.vendor.usbplayer" -> "usbplayer"), capitalize nicely
        if (looksLikeRawPackageName(rawLabel.trim(), pkg) && !trimmed.isEmpty() && Character.isLowerCase(trimmed.charAt(0))) {
            return Character.toUpperCase(trimmed.charAt(0)) + trimmed.substring(1);
        }

        return trimmed;
    }

    private static boolean looksLikeRawPackageName(String s, String pkg) {
        if (s == null || s.isEmpty() || s.contains(" ")) return false;
        if (pkg != null && pkg.contains(".") && s.equalsIgnoreCase(pkg)) return true;
        int dots = 0;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == '.') dots++;
        }
        if (dots >= 2) return true;
        if (dots == 1) {
            String lower = s.toLowerCase(Locale.US);
            return lower.startsWith("com.") || lower.startsWith("org.")
                    || lower.startsWith("net.") || lower.startsWith("android.")
                    || lower.startsWith("tv.") || lower.startsWith("io.")
                    || lower.startsWith("app.");
        }
        return false;
    }

    private static boolean isDedicatedTvSettingsPkg(String pkgLower) {
        return "org.droidtv.settings".equals(pkgLower)
                || "com.android.tv.settings".equals(pkgLower)
                || pkgLower.contains(".tv.settings")
                || pkgLower.endsWith(".tvsettings")
                || pkgLower.contains("oemsettings");
    }

    private static boolean isKnownOemSettingsOrMediaPkg(String pkgLower, String compactLabel) {
        if ("tvsettings".equals(compactLabel) || "mediacenter".equals(compactLabel)
                || "filemanager".equals(compactLabel) || "mediabrowser".equals(compactLabel)
                || "contentexplorer".equals(compactLabel) || "livetv".equals(compactLabel)) {
            return true;
        }
        return pkgLower.contains("oemsettings") || pkgLower.contains("droidtv")
                || pkgLower.contains("mediatek") || pkgLower.contains("realtek");
    }

    private static boolean shouldSplitCamelCase(String word, boolean isSystemApp) {
        if (word.length() < 5) return false;
        String lower = word.toLowerCase(Locale.US);
        if (PRESERVE_BRANDS.contains(lower)) return false;

        boolean hasCamelBoundary = false;
        for (int i = 1; i < word.length(); i++) {
            char curr = word.charAt(i);
            char prev = word.charAt(i - 1);
            if (Character.isUpperCase(curr) && Character.isLowerCase(prev)) {
                hasCamelBoundary = true;
                break;
            }
            if (Character.isUpperCase(curr) && Character.isUpperCase(prev)
                    && (i + 1 < word.length()) && Character.isLowerCase(word.charAt(i + 1))) {
                hasCamelBoundary = true;
                break;
            }
        }
        if (!hasCamelBoundary) return false;

        for (String suffix : TECHNICAL_CAMEL_SUFFIXES) {
            if (word.endsWith(suffix) && word.length() > suffix.length()) {
                return true;
            }
        }
        return isSystemApp;
    }

    private static String splitCamelCase(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 4);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (i > 0 && Character.isUpperCase(c)) {
                char prev = s.charAt(i - 1);
                boolean prevLower = Character.isLowerCase(prev);
                boolean nextLower = (i + 1 < s.length()) && Character.isLowerCase(s.charAt(i + 1));
                if (prevLower || (Character.isUpperCase(prev) && nextLower)) {
                    sb.append(' ');
                }
            }
            sb.append(c);
        }
        return sb.toString().trim();
    }

    private static String humanizeSnakeCase(String s) {
        String[] parts = s.split("_+");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            if (part.equalsIgnoreCase("tv") || part.equalsIgnoreCase("usb")
                    || part.equalsIgnoreCase("hdmi") || part.equalsIgnoreCase("dtv")
                    || part.equalsIgnoreCase("iptv") || part.equalsIgnoreCase("ott")) {
                sb.append(part.toUpperCase(Locale.US));
            } else {
                sb.append(Character.toUpperCase(part.charAt(0)));
                if (part.length() > 1) {
                    sb.append(part.substring(1).toLowerCase(Locale.US));
                }
            }
        }
        return sb.length() > 0 ? sb.toString() : s;
    }

    private static String compactKey(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isLetterOrDigit(c)) {
                sb.append(Character.toLowerCase(c));
            }
        }
        return sb.toString();
    }

    private static String pick(String[] vals, int lang, String fallback) {
        if (vals == null || vals.length == 0) return fallback;
        if (lang < 0 || lang >= vals.length) lang = L10n.LANG_TR;
        return vals[lang];
    }
}
