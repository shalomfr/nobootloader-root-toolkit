package org.nobootloader.roottoolkit;

import android.content.Context;

/**
 * Metadata and logic for the static su binary (Magisk-based).
 */
final class StaticSu {
    static final String ASSET_NAME = "su-static";
    static final String TARGET_PATH = "/data/local/tmp/su";

    private StaticSu() {}

    static boolean isStaged() {
        try {
            java.io.File file = new java.io.File(TARGET_PATH);
            return file.exists() && file.canExecute();
        } catch (Exception ignored) {
            return false;
        }
    }

    static String warning() {
        return "הכנת su סטטי ב-storage:\n\n"
                + "הפעולה תעתיק בינארי של Magisk (arm64-v8a) אל " + TARGET_PATH + ".\n"
                + "כדי שהבינארי יוכל להעניק Root לאפליקציות אחרות, עליך להשתמש ב-Root "
                + "הזמני שהשגת מה-Exploit כדי לתת לו הרשאת SetUID:\n"
                + "chmod 6755 " + TARGET_PATH + "\n\n"
                + "לאחר מכן, תוכל להריץ פקודות Root מכל מקום באמצעות הנתיב המלא, "
                + "או להוסיף אותו ל-PATH הזמני של ה-Shell שלך.\n\n"
                + "אזהרה: בסמסונג (Android 11+), מנגנוני RKP/KAP עלולים לזהות בינארי "
                + "עם SetUID בתיקייה זמנית ולחסום אותו. הפעולה אינה משנה את מחיצת ה-System.";
    }
}
