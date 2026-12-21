package org.nobootloader.roottoolkit;

import java.io.File;

/**
 * Detects a root implementation that is already installed.
 *
 * This never changes device state: it looks for well-known manager directories
 * and, if a su binary is present, asks it for the current identity.
 */
final class RootDetector {

    private static final String[] SU_PATHS = {
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/su/bin/su",
            "/vendor/bin/su",
            "/system/sbin/su",
            "/data/local/bin/su",
            "/data/local/xbin/su",
            "/data/adb/ksu/bin/su",
            "/data/adb/ap/bin/su",
    };

    private RootDetector() {
    }

    /** Returns the manager name, or an empty string when nothing was found. */
    static String manager() {
        if (new File("/data/adb/ksu").isDirectory()) {
            return "KernelSU";
        }
        if (new File("/data/adb/ap").isDirectory()) {
            return "APatch";
        }
        if (new File("/data/adb/magisk").isDirectory() || new File("/sbin/.magisk").isDirectory()) {
            return "Magisk";
        }
        for (String path : SU_PATHS) {
            if (new File(path).exists()) {
                return "su (" + path + ")";
            }
        }
        return "";
    }

    /**
     * Tries {@code su -c id} and returns the identity line only when the shell
     * really reports uid 0. An installed-but-broken su binary returns "".
     */
    static String rootIdentity() {
        Shell.Result result = Shell.run(new String[]{"su", "-c", "id"}, 6);
        if (!result.succeeded()) {
            return "";
        }
        for (String line : result.output.split("\n")) {
            if (line.contains("uid=0")) {
                return line.trim();
            }
        }
        return "";
    }
}
