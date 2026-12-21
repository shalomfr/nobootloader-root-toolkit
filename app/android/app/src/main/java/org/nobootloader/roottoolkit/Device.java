package org.nobootloader.roottoolkit;

import android.os.Build;

import java.io.BufferedReader;
import java.io.FileReader;
import java.util.Locale;

/**
 * Device facts shared by the diagnostics report and the MTK-SU runner.
 *
 * Every field that only exists on newer releases is guarded, because the module
 * still supports Android 4.2 (API 17).
 */
final class Device {

    private Device() {
    }

    /** Build.SUPPORTED_ABIS exists only from API 21; use the legacy field before that. */
    @SuppressWarnings("deprecation")
    static String primaryAbi() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            String[] abis = Build.SUPPORTED_ABIS;
            if (abis != null && abis.length > 0 && abis[0] != null && !abis[0].isEmpty()) {
                return abis[0];
            }
        }
        String abi = Build.CPU_ABI;
        return abi == null || abi.isEmpty() ? "unknown" : abi;
    }

    /**
     * Best-effort MediaTek detection, returning the evidence that matched.
     *
     * An empty result is "no signal", not proof that the chipset is something
     * else: releases before Android 12 expose no chipset field at all, so the
     * hardware and board names plus /proc/cpuinfo are checked as well.
     */
    static String mediatekEvidence() {
        String soc = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                ? lower(Build.SOC_MANUFACTURER) : "";
        if (soc.contains("mediatek")) {
            return "SOC_MANUFACTURER=" + Build.SOC_MANUFACTURER;
        }
        String hardware = lower(Build.HARDWARE) + " " + lower(Build.BOARD);
        if (hardware.contains("mediatek") || hardware.matches(".*\\bmt[0-9]{3,4}\\b.*")) {
            return "hardware=" + Build.HARDWARE + " board=" + Build.BOARD;
        }
        if (lower(readText("/proc/cpuinfo")).contains("mediatek")) {
            return "/proc/cpuinfo mentions MediaTek";
        }
        return "";
    }

    private static String lower(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT);
    }

    private static String readText(String path) {
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new FileReader(path));
            StringBuilder text = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                text.append(line).append('\n');
            }
            return text.toString();
        } catch (Exception ignored) {
            return "";
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (Exception ignored) {
                    // Nothing useful to do if closing a read-only stream fails.
                }
            }
        }
    }
}
