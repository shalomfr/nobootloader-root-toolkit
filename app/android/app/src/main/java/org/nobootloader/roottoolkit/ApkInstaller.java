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

import android.os.Build;

import java.io.InputStream;
import java.io.OutputStream;

/**
 * Hands the opt-in bundled community GhostLock fork APK to Android's package
 * installer through a PackageInstaller session. An ordinary app cannot install
 * an APK silently; the system confirmation screen is still shown. This class
 * never starts the installed app and never runs an exploit itself.
 */
final class ApkInstaller {

    static final String ACTION_INSTALL_RESULT =
            "org.nobootloader.roottoolkit.action.APK_INSTALL_RESULT";

    private static final String ASSET_NAME = GhostLock.FORK_ASSET_NAME;
    private static final String SESSION_NAME = "ghostlock-fork.apk";
    private static final String PREFS = "apk_installer";
    private static final String KEY_RESULT = "last_result";

    private ApkInstaller() {
    }

    static boolean isBundled(Context context) {
        InputStream input = null;
        try {
            input = context.getAssets().open(ASSET_NAME);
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
     * Starts Android's installer for the bundled APK. Returns null when the
     * installer was launched, otherwise a Hebrew error message. The user still
     * has to confirm the installation in the system UI.
     */
    static String installBundledFork(Activity activity) {
        if (!isBundled(activity)) {
            return "ה-APK של פורק GhostLock אינו נארז ב-build הזה.";
        }
        if (Build.VERSION.SDK_INT < 21) {
            return "מתקין החבילות הזמין כאן דורש Android 5+ (API 21); "
                    + "הפורק עצמו דורש Android 11+ (minSdk 30).";
        }
        return installWithSession(activity);
    }

    private static String installWithSession(Activity activity) {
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
            long size = assetSize(activity);
            PackageInstaller.SessionParams params =
                    new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            if (size >= 0) {
                params.setSize(size);
            }
            sessionId = installer.createSession(params);
            session = installer.openSession(sessionId);

            InputStream input = activity.getAssets().open(ASSET_NAME);
            try {
                OutputStream output = session.openWrite(SESSION_NAME, 0, size);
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
            PendingIntent pending = PendingIntent.getBroadcast(activity, 0, result, flags);
            session.commit(pending.getIntentSender());
            session.close();
            session = null;
            sessionId = -1;
            return null;
        } catch (Exception exc) {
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

    private static long assetSize(Activity activity) {
        AssetFileDescriptor descriptor = null;
        try {
            descriptor = activity.getAssets().openFd(ASSET_NAME);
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

    static void recordResult(Context context, int status, String systemMessage) {
        String text;
        if (status == PackageInstaller.STATUS_SUCCESS) {
            text = "ה-APK המצורף הותקן: GhostLock Android 11 fork ("
                    + GhostLock.FORK_PACKAGE + "). הוא לא הופעל אוטומטית.";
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
        SharedPreferences preferences =
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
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
