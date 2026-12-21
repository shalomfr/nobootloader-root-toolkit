package org.nobootloader.roottoolkit;

import android.content.Context;
import android.os.Build;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Locale;

/**
 * Compatibility checks and pinned upstream script loading for unisoc-su.
 *
 * unisoc-su abuses the EngineerMode app (com.sprd.engineermode) to reach the
 * cmd_services root service (abstract socket cmd_skt) on Unisoc/Spreadtrum
 * devices. Enabling EngineerMode and starting its reverse shell stay manual
 * (adb/Shizuku + the dialer code); the companion app checks the device, opens
 * EngineerMode, copies the commands to type there, and then talks to the
 * reverse shell on 127.0.0.1:1234 through {@link UnisocShell}.
 *
 * The upstream script is GPL-3.0 and is deliberately not committed here: it is
 * downloaded from a pinned commit, verified by SHA-256 and piped over the
 * system shell to /sdcard/unisoc-su.sh. Nothing runs until the user asks.
 */
final class UnisocSuRunner {

    static final String ENGINEERMODE_PACKAGE = "com.sprd.engineermode";
    static final String ENGINEERMODE_ACTIVITY = "com.sprd.engineermode.EngineerModeActivity";
    static final String SYSTOOLS_PACKAGE = "com.sammy.systools";

    /** Pinned to Skorpion96/unisoc-su commit d8626399 (2026-11-02). */
    static final String SCRIPT_COMMIT = "d862639979134b76a93248afe98f301a4b61e1d4";
    static final String SCRIPT_URL = "https://raw.githubusercontent.com/Skorpion96/unisoc-su/"
            + SCRIPT_COMMIT + "/unisoc-su%20shell%20scripts/unisoc-su.sh";
    static final String SCRIPT_SHA256 =
            "f0085dd58feec1cbf05a7be7ce924afbee757fe6bbe00967bacd2499377323d7";
    static final int MAX_SCRIPT_BYTES = 65536;

    /** Commands the user types into EngineerMode's Adb shell activity. */
    static final String LISTENER_COMMAND = "nc -s 127.0.0.1 -p 1234 -L sh -l";
    static final String TOYBOX_LISTENER_COMMAND = "toybox nc -s 127.0.0.1 -p 1234 -L sh -l";
    static final String SETPROP_COMMAND = "setprop persist.sys.cmdservice.enable enable";
    /** Dialer codes from the upstream enabler script (shells/UnisocEngSyshell_Enabler_Script.sh). */
    static final String ENGINEERMODE_CODE = "*#*#83781#*#*";
    static final String EMODE_KEYPAD_CODE = "*#*#983#*#*";
    static final String EMODE_ENABLE_CODE = "*983*673636#";
    /** Run with adb/Shizuku before the EMode Keypad codes on locked builds. */
    static final String EMODE_UNLOCK_PROP = "setprop persist.sys.snd.level.pwd 1";
    static final String EMODE_ENABLE_PROP = "setprop persist.sys.emode.enable 1";

    /** Main activity declared with MAIN/DEFAULT by EngineerMode; also launchable with am start. */
    static final String AM_START_COMMAND =
            "am start -n com.sprd.engineermode/com.sprd.engineermode.EngineerModeActivity";
    static final String ADB_AM_START_COMMAND = "adb shell " + AM_START_COMMAND;

    private static final int TIMEOUT_MS = 20000;
    private static volatile String cachedScript;

    private UnisocSuRunner() {
    }

    static final class Script {
        final String text;
        final String error;

        Script(String text, String error) {
            this.text = text;
            this.error = error;
        }
    }

    /** True once the pinned script was downloaded, verified and cached for this process. */
    static boolean isScriptLoaded() {
        return cachedScript != null;
    }

    /** Downloads the pinned script on first use and verifies its SHA-256. */
    static Script loadScript() {
        String cached = cachedScript;
        if (cached != null) {
            return new Script(cached, null);
        }
        HttpURLConnection connection = null;
        InputStream input = null;
        try {
            connection = (HttpURLConnection) new URL(SCRIPT_URL).openConnection();
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("User-Agent", "nobootloader-root-toolkit");
            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) {
                return new Script(null, "HTTP " + status + " בזמן הורדת unisoc-su.sh");
            }
            input = connection.getInputStream();
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = input.read(buffer)) > 0) {
                if (bytes.size() + read > MAX_SCRIPT_BYTES) {
                    return new Script(null, "unisoc-su.sh חרג מ-" + MAX_SCRIPT_BYTES
                            + " בייט; מסרבים לו");
                }
                bytes.write(buffer, 0, read);
            }
            byte[] data = bytes.toByteArray();
            String actual = sha256(data);
            if (!SCRIPT_SHA256.equalsIgnoreCase(actual)) {
                return new Script(null, "אי-התאמה ב-checksum של unisoc-su.sh; דבר לא הורץ.\n"
                        + "צפוי: " + SCRIPT_SHA256 + "\nהתקבל: " + actual);
            }
            String text = new String(data, "UTF-8");
            cachedScript = text;
            return new Script(text, null);
        } catch (Exception exc) {
            return new Script(null, "לא ניתן להוריד את unisoc-su.sh: " + exc);
        } finally {
            if (input != null) {
                try {
                    input.close();
                } catch (Exception ignored) {
                    // Stream already closed.
                }
            }
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    /**
     * Read-only compatibility summary: Android version, EngineerMode and
     * systools helper packages, hardware strings, cmd_services state and any
     * already installed root manager.
     */
    static String compatibility(Context context) {
        StringBuilder text = new StringBuilder();
        int sdk = Build.VERSION.SDK_INT;
        text.append("Android ").append(Build.VERSION.RELEASE).append(" (API ")
                .append(sdk).append("): ");
        if (sdk <= 33) {
            text.append("בתווך הנתמך (unisoc-su עובד עד Android 13)");
        } else {
            text.append("לא נתמך: Android 14+ הסיר את sharedUserId מ-EngineerMode, "
                    + "ולכן SELinux חוסם את cli-pie");
        }
        text.append('\n');

        boolean engMode = packageInstalled(context, ENGINEERMODE_PACKAGE);
        text.append("EngineerMode (").append(ENGINEERMODE_PACKAGE).append("): ")
                .append(engMode ? "מותקן"
                        : "לא נמצא (לא גרסת Unisoc, או מוסתר בפרופיל הזה)");
        text.append('\n');

        boolean systools = packageInstalled(context, SYSTOOLS_PACKAGE);
        text.append("עוזר systools (").append(SYSTOOLS_PACKAGE).append("): ")
                .append(systools ? "מותקן (מספק את cli-pie)"
                        : "לא מותקן; unisoc-su.sh צריך את הבינארי cli-pie שלו");
        text.append('\n');

        String platform = getProp("ro.board.platform");
        text.append("חומרה: ").append(nullToEmpty(Build.HARDWARE))
                .append(" / board ").append(nullToEmpty(Build.BOARD));
        if (!platform.isEmpty()) {
            text.append(" / platform ").append(platform);
        }
        text.append(unisocSignal(context, platform)
                ? " (זוהה סימן Unisoc)" : " (אין סימן Unisoc)");
        text.append('\n');

        String cmdServices = getProp("init.svc.cmd_services");
        text.append("cmd_services: ")
                .append(cmdServices.isEmpty() ? "לא ידוע או לא מוגדר" : cmdServices);
        String manager = RootDetector.manager();
        text.append("\nroot קיים: ").append(manager.isEmpty() ? "לא זוהה" : manager);
        return text.toString();
    }

    static boolean packageInstalled(Context context, String packageName) {
        try {
            return context.getPackageManager().getPackageInfo(packageName, 0) != null;
        } catch (Exception exc) {
            return false;
        }
    }

    private static boolean unisocSignal(Context context, String platform) {
        if (packageInstalled(context, ENGINEERMODE_PACKAGE)) {
            return true;
        }
        String blob = (nullToEmpty(Build.HARDWARE) + " " + nullToEmpty(Build.BOARD) + " "
                + nullToEmpty(platform)).toLowerCase(Locale.ROOT);
        return blob.contains("sprd") || blob.contains("unisoc") || blob.contains("spreadtrum");
    }

    private static String getProp(String name) {
        Shell.Result result = Shell.run(new String[]{"getprop", name}, 4);
        return result.succeeded() ? result.output.trim() : "";
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static String sha256(byte[] data) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] bytes = digest.digest(data);
        StringBuilder hex = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) {
            hex.append(Character.forDigit((value >> 4) & 0xF, 16));
            hex.append(Character.forDigit(value & 0xF, 16));
        }
        return hex.toString();
    }
}
