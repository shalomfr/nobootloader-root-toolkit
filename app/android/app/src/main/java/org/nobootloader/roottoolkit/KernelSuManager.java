package org.nobootloader.roottoolkit;

import android.content.Context;

/**
 * Metadata and warning text for the opt-in bundled BakaSU manager APK.
 *
 * BakaSU (formerly ReSukiSU) is a KernelSU-family manager. The unverified
 * community GhostLock Android 11 fork looks for its libksud.so and calls
 * `ksud late-load` from its root script. Installing this manager alone grants
 * no root and loads no kernel module; it is useful only when the exploit runs
 * with a matching kernel profile and the manager has a compatible KMI.
 *
 * The APK is never committed to git. The opt-in Gradle build fetches the
 * pinned release, verifies its SHA-256, and stages it as an asset. The app only
 * hands it to Android's package installer after explicit user confirmation.
 */
final class KernelSuManager {

    static final String DISPLAY_NAME = "BakaSU";
    static final String VERSION_NAME = "v1.0.0";
    static final int VERSION_CODE = 35341;
    static final String PACKAGE = "com.resukisu.resukisu";
    static final String ASSET_NAME = "kernelsu-manager.apk";
    static final String APK_FILE_NAME =
            "BakaSU_v1.0.0_35341-arm64-v8a-release.apk";
    static final String REPO_URL = "https://github.com/Baka-SU/BakaSU";
    static final String RELEASE_URL =
            "https://github.com/Baka-SU/BakaSU/releases/tag/v1.0.0";
    static final String APK_URL =
            "https://github.com/Baka-SU/BakaSU/releases/download/v1.0.0/"
                    + APK_FILE_NAME;
    static final String COMMIT = "5a0e8dd6cbfe62690d8060a3c3e98d35fe686eac";
    static final String APK_SHA256 =
            "5c6bcda2f965bdefbdbb80ed4e9ebe0999c8619985beef4aee1c37bc4932a8da";
    static final int MIN_SDK = 26;
    static final String ABI = "arm64-v8a";
    static final String LICENSE = "GPL-3.0";

    private KernelSuManager() {
    }

    static boolean isInstalled(Context context) {
        try {
            context.getPackageManager().getPackageInfo(PACKAGE, 0);
            return true;
        } catch (Exception exc) {
            return false;
        }
    }

    static String installWarning() {
        return "האפליקציה המצורפת: BakaSU " + VERSION_NAME
                + " (לשעבר ReSukiSU), מנהל ממשפחת KernelSU מהמאגר " + REPO_URL
                + " (תג v1.0.0, commit " + COMMIT + "), חבילה " + PACKAGE
                + ", minSdk 26 (Android 8.0+), arm64-v8a בלבד, רישיון GPL-3.0.\n"
                + "ה-APK נבדק לפי SHA-256 בעת הבנייה: " + APK_SHA256 + ".\n"
                + "חתימת ה-APK: v2, תעודה CN=ReSukiSU; אינה חתימה של הפרויקט הזה.\n\n"
                + "מה זה עושה: זוהי אפליקציית מנהל בלבד. התקנתה אינה מעניקה root, "
                + "אינה מתקינה דרייבר או מודול kernel ואינה טוענת את KernelSU. "
                + "פורק GhostLock מחפש את libksud.so שלה (" + PACKAGE + ") ומריץ "
                + "ממנו ksud late-load רק אחרי שניצול GhostLock עם פרופיל תואם "
                + "ל-build הצליח. גם אז נדרשים KMI ומודול kernelsu.ko תואמים.\n\n"
                + "מגבלות: הפרופילים המובנים של הפורק הם לקרנלי 5.15, 6.1, 6.6 "
                + "ו-6.12 (Android 13–16); אין בו Exynos, Samsung/Galaxy או "
                + "פרופיל Android 11. לפי מחרוזות KMI ב-libksud.so של BakaSU, "
                + "ה-late-load המובנה מכוון ל-android12-5.10, android13-5.10, "
                + "android13-5.15, android14-5.15, android14-6.1, android15-6.6, "
                + "android16-6.12 ו-android17-6.18; אין בו android11-5.4 או KMI "
                + "ל-4.14/4.19. לכן התקנת BakaSU אינה הופכת את המכשיר ל-root "
                + "ואינה מוכיחה תאימות.\n\n"
                + "הרשאות ה-APK: ה-manifest של BakaSU מבקש הרשאות רחבות מעבר "
                + "לנדרש להעברת ksud, ובהן INTERNET, ACCESS_NETWORK_STATE, "
                + "REQUEST_INSTALL_PACKAGES, RECEIVE_BOOT_COMPLETED, התראות, "
                + "מיקום (עד API 32), Bluetooth/Wi-Fi קרוב (כולל "
                + "NEARBY_WIFI_DEVICES ו-BLUETOOTH_CONNECT) והרצת שירותי "
                + "companion ברקע. אלה הרשאות ה-APK של upstream עצמו, לא של "
                + "האפליקציה הזו.\n\n"
                + "הכפתור רק מעביר את ה-APK למתקין של אנדרואיד; צריך לאשר במסך המערכת. "
                + "האפליקציה לא תופעל אוטומטית.";
    }
}
