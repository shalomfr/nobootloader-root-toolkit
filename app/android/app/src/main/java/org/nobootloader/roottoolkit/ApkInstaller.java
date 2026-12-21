package org.nobootloader.roottoolkit;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInstaller;
import android.content.res.AssetFileDescriptor;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import java.io.InputStream;
import java.io.OutputStream;

/**
 * Hands an opt-in bundled APK asset (the community GhostLock fork or the
 * BakaSU KernelSU-family manager) to Android's package installer through a
 * PackageInstaller session. An ordinary app cannot install an APK silently;
 * the system confirmation screen is still shown. This class never starts the
 * installed app and never runs an exploit itself.
 */
final class ApkInstaller {

    static final String ACTION_INSTALL_RESULT =
            "org.nobootloader.roottoolkit.action.APK_INSTALL_RESULT";

    private static final String PREFS = "apk_installer";
    private static final String KEY_RESULT = "last_result";
    private static final String KEY_PENDING_NAME = "pending_name";
    private static final String KEY_PENDING_PACKAGE = "pending_package";

    private static final class Target {
        final String assetName;
        final String sessionName;
        final String displayName;
        final String packageName;
        final int requestCode;
        final int minSdk;
        final String minSdkLabel;
        final String unavailableMessage;

        Target(String assetName, String sessionName, String displayName,
               String packageName, int requestCode, int minSdk,
               String minSdkLabel, String unavailableMessage) {
            this.assetName = assetName;
            this.sessionName = sessionName;
            this.displayName = displayName;
            this.packageName = packageName;
            this.requestCode = requestCode;
            this.minSdk = minSdk;
            this.minSdkLabel = minSdkLabel;
            this.unavailableMessage = unavailableMessage;
        }
    }

    private static final Target FORK = new Target(
            GhostLock.FORK_ASSET_NAME,
            "ghostlock-fork.apk",
            "GhostLock Android 11 fork",
            GhostLock.FORK_PACKAGE,
            0,
            30,
            "Android 11+ (minSdk 30)",
            "ה-APK של פורק GhostLock אינו נארז ב-build הזה.");

    private static final Target KERNEL_SU_MANAGER = new Target(
            KernelSuManager.ASSET_NAME,
            "kernelsu-manager.apk",
            KernelSuManager.DISPLAY_NAME + " " + KernelSuManager.VERSION_NAME
                    + " (מנהל KernelSU)",
            KernelSuManager.PACKAGE,
            1,
            KernelSuManager.MIN_SDK,
            "Android 8.0+ (minSdk 26)",
            "ה-APK של BakaSU (מנהל KernelSU) אינו נארז ב-build הזה.");

    private ApkInstaller() {
    }

    static boolean isBundled(Context context, String assetName) {
        InputStream input = null;
        try {
            input = context.getAssets().open(assetName);
            return true;
        } catch (Exception exc) {
            return false;
        } finally {
            if (input != null) {
                try {
                    input.close();
                } catch (Exception ignored) {
                    // Nothing useful to do if closing a read-only asset fails.
                }
            }
        }
    }

    static boolean canInstall(Context context) {
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                return context.getPackageManager().canRequestPackageInstalls();
            } catch (RuntimeException exc) {
                return false;
            }
        }
        return true;
    }

    static void openInstallPermissionSettings(Activity activity) {
        if (Build.VERSION.SDK_INT < 26) {
            return;
        }
        try {
            activity.startActivity(new Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + activity.getPackageName())));
        } catch (RuntimeException exc) {
            try {
                activity.startActivity(new Intent(Settings.ACTION_SECURITY_SETTINGS));
            } catch (RuntimeException ignored) {
                // The caller falls back to its status text when no settings screen opens.
            }
        }
    }

    /**
     * Starts Android's installer for the bundled GhostLock fork APK. Returns
     * null when the installer was launched, otherwise a Hebrew error message.
     */
    static String installBundledFork(Activity activity) {
        return installBundled(activity, FORK);
    }

    /**
     * Starts Android's installer for the bundled BakaSU manager APK. Returns
     * null when the installer was launched, otherwise a Hebrew error message.
     */
    static String installBundledKernelSuManager(Activity activity) {
        return installBundled(activity, KERNEL_SU_MANAGER);
    }

    private static String installBundled(Activity activity, Target target) {
        if (!isBundled(activity, target.assetName)) {
            return target.unavailableMessage;
        }
        if (Build.VERSION.SDK_INT < 21) {
            return "מתקין החבילות הזמין כאן דורש Android 5+ (API 21); "
                    + target.displayName + " דורש " + target.minSdkLabel + ".";
        }
        if (Build.VERSION.SDK_INT < target.minSdk) {
            return target.displayName + " דורש " + target.minSdkLabel
                    + "; המכשיר מריץ API " + Build.VERSION.SDK_INT + ".";
        }
        return installWithSession(activity, target);
    }

    private static String installWithSession(Activity activity, Target target) {
        PackageInstaller installer;
        try {
            installer = activity.getPackageManager().getPackageInstaller();
        } catch (RuntimeException exc) {
            return "לא ניתן לגשת למתקין החבילות: " + exc.getClass().getSimpleName();
        }
        if (installer == null) {
            return "מתקין החבילות אינו זמין במכשיר.";
        }

        PackageInstaller.Session session = null;
        int sessionId = -1;
        try {
            String sessionName = target.sessionName;
            long size = assetSize(activity, target.assetName);
            PackageInstaller.SessionParams params =
                    new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            if (size >= 0) {
                params.setSize(size);
            }
            sessionId = installer.createSession(params);
            session = installer.openSession(sessionId);

            InputStream input = activity.getAssets().open(target.assetName);
            try {
                OutputStream output = session.openWrite(sessionName, 0, size);
                try {
                    byte[] buffer = new byte[8192];
                    int read;
                    while ((read = input.read(buffer)) != -1) {
                        output.write(buffer, 0, read);
                    }
                    session.fsync(output);
                } finally {
                    output.close();
                }
            } finally {
                input.close();
            }

            Intent result = new Intent(activity, ApkInstallReceiver.class);
            result.setAction(ACTION_INSTALL_RESULT);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 31) {
                // The system fills installer result extras into this explicit,
                // app-private broadcast PendingIntent.
                flags |= PendingIntent.FLAG_MUTABLE;
            }
            setPending(activity, target.displayName, target.packageName);
            PendingIntent pending = PendingIntent.getBroadcast(
                    activity, target.requestCode, result, flags);
            session.commit(pending.getIntentSender());
            session.close();
            session = null;
            sessionId = -1;
            return null;
        } catch (Exception exc) {
            clearPending(activity);
            if (session != null) {
                try {
                    session.close();
                } catch (Exception ignored) {
                    // Already failing.
                }
            }
            if (sessionId >= 0) {
                try {
                    installer.abandonSession(sessionId);
                } catch (Exception ignored) {
                    // The session may already be gone.
                }
            }
            return "לא ניתן להעביר את ה-APK למתקין של אנדרואיד: "
                    + exc.getClass().getSimpleName();
        }
    }

    private static long assetSize(Activity activity, String assetName) {
        AssetFileDescriptor descriptor = null;
        try {
            descriptor = activity.getAssets().openFd(assetName);
            return descriptor.getLength();
        } catch (Exception exc) {
            return -1L;
        } finally {
            if (descriptor != null) {
                try {
                    descriptor.close();
                } catch (Exception ignored) {
                    // Read-only descriptor.
                }
            }
        }
    }

    private static void setPending(Context context, String displayName, String packageName) {
        SharedPreferences preferences =
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        preferences.edit()
                .putString(KEY_PENDING_NAME, displayName)
                .putString(KEY_PENDING_PACKAGE, packageName)
                .apply();
    }

    private static void clearPending(Context context) {
        SharedPreferences preferences =
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        preferences.edit()
                .remove(KEY_PENDING_NAME)
                .remove(KEY_PENDING_PACKAGE)
                .apply();
    }

    static void recordResult(Context context, int status, String systemMessage) {
        SharedPreferences preferences =
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String name = preferences.getString(KEY_PENDING_NAME, null);
        String packageName = preferences.getString(KEY_PENDING_PACKAGE, null);
        preferences.edit()
                .remove(KEY_PENDING_NAME)
                .remove(KEY_PENDING_PACKAGE)
                .apply();
        String label = name == null || name.trim().isEmpty() ? "ה-APK המצורף" : name;
        String packageSuffix = packageName == null || packageName.trim().isEmpty()
                ? "" : " (" + packageName + ")";
        String text;
        if (status == PackageInstaller.STATUS_SUCCESS) {
            text = "ה-APK המצורף הותקן: " + label + packageSuffix
                    + ". הוא לא הופעל אוטומטית.";
        } else if (status == PackageInstaller.STATUS_FAILURE_ABORTED) {
            text = "ההתקנה בוטלה או נדחתה במסך המערכת; ה-APK המצורף לא הותקן.";
        } else if (status == PackageInstaller.STATUS_FAILURE_CONFLICT) {
            text = "ההתקנה נכשלה בגלל התנגשות חבילה או חתימה; ה-APK המצורף לא הותקן.";
        } else if (status == PackageInstaller.STATUS_FAILURE_STORAGE) {
            text = "ההתקנה נכשלה בגלל מקום אחסון; ה-APK המצורף לא הותקן.";
        } else if (status == PackageInstaller.STATUS_FAILURE_INCOMPATIBLE) {
            text = "ההתקנה נכשלה: ה-APK אינו תואם את המכשיר (למשל ABI או גרסת Android).";
        } else {
            text = "ההתקנה נכשלה (קוד " + status + "); ה-APK המצורף לא הותקן.";
        }
        if (status != PackageInstaller.STATUS_SUCCESS
                && systemMessage != null && !systemMessage.trim().isEmpty()) {
            text += " הודעת המערכת: " + systemMessage.trim();
        }
        preferences.edit().putString(KEY_RESULT, text).apply();
    }

    static String takeResult(Context context) {
        SharedPreferences preferences =
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String result = preferences.getString(KEY_RESULT, null);
        if (result != null) {
            preferences.edit().remove(KEY_RESULT).apply();
        }
        return result;
    }
}
