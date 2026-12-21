package org.nobootloader.roottoolkit;

import android.content.Context;
import android.os.Build;

/**
 * Compatibility checks and execution for mtk-su, the MediaTek temporary root
 * exploit documented in docs/mtk-su.md.
 *
 * mtk-su raises the current shell to uid 0 for the lifetime of the process and
 * is lost on reboot. It never installs a manager and never survives a restart.
 */
final class MtkSuRunner {

    /** mtk-su usually finishes in a second or two; a hang means it failed. */
    static final int TIMEOUT_SECONDS = 25;

    private MtkSuRunner() {
    }

    /** Returns an empty string when the device looks like a plausible target. */
    static String compatibility() {
        String evidence = Device.mediatekEvidence();
        if (evidence.isEmpty()) {
            return "No MediaTek signal on this device, so mtk-su does not apply.";
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return "MediaTek detected (" + evidence + "), but this is Android 10 or newer. "
                    + "mtk-su targets Android 9 and older, and Android 10+ also blocks "
                    + "executing binaries from app storage.";
        }
        return "";
    }

    static final class Outcome {
        final boolean rooted;
        final String output;

        Outcome(boolean rooted, String output) {
            this.rooted = rooted;
            this.output = output;
        }
    }

    static Outcome run(Context context, String command) {
        String prepared = MtkSuProvider.prepare(context);
        if (!prepared.isEmpty()) {
            return new Outcome(false, prepared);
        }
        String target = command == null || command.trim().isEmpty() ? "id" : command.trim();
        Shell.Result result = Shell.run(
                new String[]{MtkSuProvider.binary(context).getAbsolutePath(), "-c", target},
                TIMEOUT_SECONDS);
        boolean rooted = result.output.contains("uid=0") || result.output.contains("UID: 0");
        return new Outcome(rooted, result.output);
    }
}
