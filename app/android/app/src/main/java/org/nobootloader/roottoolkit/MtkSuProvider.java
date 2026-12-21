package org.nobootloader.roottoolkit;

import android.content.Context;
import android.os.Build;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Provides the mtk-su binary for the current ABI, either from an asset bundled
 * at build time or by fetching the pinned r20 archive and verifying its SHA-256.
 *
 * The binary is never committed to the repository: the upstream project
 * declares no license and antivirus engines classify the binaries as exploits.
 * Builds made with {@code -PbundleMtkSu=true} stage the verified binary as an
 * asset, which produces an APK that works without network access; every other
 * build downloads it on first use.
 */
final class MtkSuProvider {

    static final String ARCHIVE_URL =
            "https://raw.githubusercontent.com/pikpikcu/mtk-su/master/mtk-su_r20.zip";

    /**
     * SHA-256 of mtk-su_r20.zip as published in pikpikcu/mtk-su (82,447 bytes).
     * A mismatch aborts the whole operation instead of running anything.
     */
    static final String ARCHIVE_SHA256 =
            "35074de50087b7f34dffb1252bd271eee5b59401933e757855bc89e473505b37";

    static final String ARM64_ENTRY = "arm64/mtk-su";
    static final String ARM_ENTRY = "arm/mtk-su";

    /** Asset names produced by the optional -PbundleMtkSu=true build. */
    static final String ARM64_ASSET = "mtk-su-arm64";
    static final String ARM_ASSET = "mtk-su-arm";

    private static final int TIMEOUT_MS = 20000;
    private static final int BUFFER_SIZE = 8192;

    private MtkSuProvider() {
    }

    static File binary(Context context) {
        return new File(context.getFilesDir(), "mtk-su");
    }

    /** Returns an empty string on success, or a message explaining why it stopped. */
    static String prepare(Context context) {
        File binary = binary(context);
        if (binary.isFile() && binary.length() > 0) {
            return "";
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return "Android 10 ומעלה מסרבות להריץ קבצים שנכתבו לאחסון האפליקציה, "
                    + "ו-mtk-su מיועד רק ל-Android 9 ומטה. השתמשו באפליקציית טרמינל "
                    + "או ב-ADB במכשיר הפגיע במקום.";
        }
        String entry = entryForAbi(Device.primaryAbi());
        if (entry == null) {
            return "אין build של mtk-su ל-ABI " + Device.primaryAbi()
                    + " (במקור יש רק arm ו-arm64).";
        }
        String asset = assetForAbi(Device.primaryAbi());
        if (asset != null && hasAsset(context, asset)) {
            return extractAsset(context, asset, binary);
        }
        File archive = new File(context.getCacheDir(), "mtk-su_r20.zip");
        try {
            download(ARCHIVE_URL, archive);
            String actual = sha256(archive);
            if (!ARCHIVE_SHA256.equalsIgnoreCase(actual)) {
                return "אי-התאמה ב-checksum של הארכיון שהורד; דבר לא הורץ.\n"
                        + "צפוי: " + ARCHIVE_SHA256 + "\nהתקבל: " + actual;
            }
            extract(archive, entry, binary);
            if (!binary.setExecutable(true, false)) {
                binary.delete();
                return "חולץ mtk-su אבל לא ניתן לסמן אותו כהרצת פקודה.";
            }
            return "";
        } catch (Exception exc) {
            binary.delete();
            return "לא ניתן להכין את mtk-su: " + exc;
        } finally {
            archive.delete();
        }
    }

    static String entryForAbi(String abi) {
        if (abi == null) {
            return null;
        }
        if ("arm64-v8a".equals(abi)) {
            return ARM64_ENTRY;
        }
        if ("armeabi-v7a".equals(abi) || "armeabi".equals(abi)) {
            return ARM_ENTRY;
        }
        return null;
    }

    static String assetForAbi(String abi) {
        if (abi == null) {
            return null;
        }
        if ("arm64-v8a".equals(abi)) {
            return ARM64_ASSET;
        }
        if ("armeabi-v7a".equals(abi) || "armeabi".equals(abi)) {
            return ARM_ASSET;
        }
        return null;
    }

    /** True when the APK was built with -PbundleMtkSu=true and ships the binary. */
    static boolean isBundled(Context context) {
        String asset = assetForAbi(Device.primaryAbi());
        return asset != null && hasAsset(context, asset);
    }

    /** True after prepare() has extracted an executable mtk-su into filesDir. */
    static boolean isPrepared(Context context) {
        File binary = binary(context);
        return binary.isFile() && binary.length() > 0;
    }

    /** Opens the optional bundled asset and returns whether it exists. */
    private static boolean hasAsset(Context context, String assetName) {
        InputStream input = null;
        try {
            input = context.getAssets().open(assetName);
            return true;
        } catch (Exception ignored) {
            return false;
        } finally {
            closeQuietly(input);
        }
    }

    private static String extractAsset(Context context, String assetName, File target) {
        InputStream input = null;
        OutputStream output = null;
        try {
            input = context.getAssets().open(assetName);
            output = new FileOutputStream(target);
            copy(input, output);
            if (!target.setExecutable(true, false)) {
                target.delete();
                return "חולץ mtk-su המוצמד אבל לא ניתן לסמן אותו כהרצת פקודה.";
            }
            return "";
        } catch (Exception exc) {
            target.delete();
            return "לא ניתן לחלץ את mtk-su המוצמד: " + exc;
        } finally {
            closeQuietly(input);
            closeQuietly(output);
        }
    }

    private static void download(String url, File target) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(TIMEOUT_MS);
        connection.setReadTimeout(TIMEOUT_MS);
        connection.setInstanceFollowRedirects(true);
        connection.setRequestProperty("User-Agent", "nobootloader-root-toolkit");
        InputStream input = null;
        OutputStream output = null;
        try {
            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) {
                throw new IOException("HTTP " + status + " מהכתובת " + url);
            }
            input = connection.getInputStream();
            output = new FileOutputStream(target);
            copy(input, output);
        } finally {
            closeQuietly(input);
            closeQuietly(output);
            connection.disconnect();
        }
    }

    private static String sha256(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        InputStream input = null;
        try {
            input = new FileInputStream(file);
            byte[] buffer = new byte[BUFFER_SIZE];
            int read;
            while ((read = input.read(buffer)) > 0) {
                digest.update(buffer, 0, read);
            }
        } finally {
            closeQuietly(input);
        }
        byte[] bytes = digest.digest();
        StringBuilder hex = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) {
            hex.append(Character.forDigit((value >> 4) & 0xF, 16));
            hex.append(Character.forDigit(value & 0xF, 16));
        }
        return hex.toString();
    }

    private static void extract(File archive, String entryName, File target) throws IOException {
        ZipFile zip = new ZipFile(archive);
        InputStream input = null;
        OutputStream output = null;
        try {
            ZipEntry entry = zip.getEntry(entryName);
            if (entry == null) {
                throw new IOException("בארכיון אין " + entryName);
            }
            input = zip.getInputStream(entry);
            output = new FileOutputStream(target);
            copy(input, output);
        } finally {
            closeQuietly(input);
            closeQuietly(output);
            zip.close();
        }
    }

    private static void copy(InputStream input, OutputStream output) throws IOException {
        byte[] buffer = new byte[BUFFER_SIZE];
        int read;
        while ((read = input.read(buffer)) > 0) {
            output.write(buffer, 0, read);
        }
        output.flush();
    }

    private static void closeQuietly(Object stream) {
        if (stream instanceof InputStream) {
            try {
                ((InputStream) stream).close();
            } catch (Exception ignored) {
                // Already closed.
            }
        } else if (stream instanceof OutputStream) {
            try {
                ((OutputStream) stream).close();
            } catch (Exception ignored) {
                // Already closed.
            }
        }
    }
}
