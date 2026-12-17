package com.dursun.atvlauncher;

import android.content.pm.ApplicationInfo;
import android.content.pm.ResolveInfo;

import java.util.Locale;

/**
 * Brand-agnostic universal filter for internal OEM setup wizards, factory tests,
 * engineering menus, and chipset diagnostics across Philips, Sony, TCL, Xiaomi,
 * Onvo, Dijitsu, Vestel, Hisense, Skyworth, and MediaTek/Realtek/Amlogic/MStar/Qualcomm ROMs.
 *
 * SAFETY GUARANTEES:
 * 1. Real Android TV apps (isLeanback == true) are NEVER filtered.
 * 2. User-installed sideloaded or Play Store APKs (!FLAG_SYSTEM) are NEVER filtered.
 * 3. Essential user-facing system apps (Settings, Live TV, File Manager, Browser, etc.) are NEVER filtered.
 * 4. Users can override and reveal all OEM utilities via Settings -> "Sistem Sihirbazlarını Göster".
 */
public final class OemAppFilter {

    private static final String[] PROTECTED_SYSTEM_TOKENS = {
            ".settings",
            ".tvsettings",
            "droidtv.settings",
            "playtv",
            "livetv",
            "tvcenter",
            "filemanager",
            "contentexplorer",
            "mediacenter",
            "vending",
            "browser",
            "gallery",
            "deskclock",
            "calendar",
            "camera"
    };

    private static final String[] OEM_WIZARD_OR_FACTORY_TOKENS = {
            // Setup, OOBE & OEM registration wizards
            "setupwizard",
            "devicesetup",
            "nettvregistration",
            "setupwraith",
            "initialsetup",
            "firsttime",
            "tvsetup",
            "partner.setup",
            "gtv.setup",
            "provision",
            ".oobe",
            "oobe.",
            ".ftu",
            "retaildemo",
            "shopdemo",
            "storemode",
            "demomode",
            // Factory, engineering & chipset diagnostics (MediaTek, Realtek, Amlogic, MStar, Qualcomm)
            "factorytest",
            "factorymode",
            "factorymenu",
            "factory_",
            ".factory",
            "engmode",
            "engineermode",
            "engineering",
            "mtklog",
            "mtklogger",
            "mtk.em",
            "mediatek.tvinput",
            "tvinputtest",
            "tunertest",
            "tuner_test",
            "autotest",
            "agingtest",
            "burnin",
            "stresstest",
            "stress_test",
            "hardwaretest",
            "hwtest",
            "selftest",
            "qctest",
            "qc_test",
            "mmitest",
            ".mmi",
            ".cit",
            "cit.",
            "bugreportsender",
            "bugreport",
            "snwriter",
            "macwriter",
            "keyprovision",
            "hdcpkey"
    };

    private static final String[] OEM_UTILITY_ACTIVITY_SUFFIXES = {
            "TestActivity",
            "SetupWizardActivity",
            "LanguageSettingsActivity",
            "EngineeringActivity",
            "FactoryActivity",
            "FactoryTestActivity",
            "FactoryModeActivity",
            "OobeActivity",
            "ProvisionActivity",
            "DemoModeActivity",
            "AgingTestActivity",
            "BurnInActivity",
            "DiagActivity",
            "CalibrationActivity"
    };

    private OemAppFilter() {}

    public static boolean shouldFilter(
            String pkg,
            ResolveInfo ri,
            boolean isLeanback,
            boolean showOemUtilities) {
        if (showOemUtilities) return false;
        if (isLeanback) return false;
        if (pkg == null || ri == null || ri.activityInfo == null) return false;

        ApplicationInfo ai = ri.activityInfo.applicationInfo;
        boolean isSystem = (ai != null) && ((ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0);
        if (!isSystem) return false;

        return matchesOemUtilityHeuristic(pkg, ri.activityInfo.name);
    }

    static boolean matchesOemUtilityHeuristic(String pkg, String activityName) {
        if (pkg == null) return false;
        String p = pkg.toLowerCase(Locale.US);

        for (String safe : PROTECTED_SYSTEM_TOKENS) {
            if (p.contains(safe)) {
                return false;
            }
        }

        for (String token : OEM_WIZARD_OR_FACTORY_TOKENS) {
            if (p.contains(token)) {
                return true;
            }
        }

        if (activityName != null && !activityName.isEmpty()) {
            for (String suffix : OEM_UTILITY_ACTIVITY_SUFFIXES) {
                if (activityName.endsWith(suffix)) {
                    return true;
                }
            }
        }

        return false;
    }
}
