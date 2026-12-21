package org.nobootloader.roottoolkit;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

/**
 * Runs an external process and collects its merged stdout/stderr with a hard
 * timeout, so a hanging exploit cannot freeze the caller forever.
 *
 * Process.waitFor(long, TimeUnit) only exists from API 26, so the deadline is
 * enforced by polling exitValue() instead.
 */
final class Shell {

    private Shell() {
    }

    static final class Result {
        final int exitCode;
        final String output;
        final boolean timedOut;

        Result(int exitCode, String output, boolean timedOut) {
            this.exitCode = exitCode;
            this.output = output;
            this.timedOut = timedOut;
        }

        boolean succeeded() {
            return !timedOut && exitCode == 0;
        }
    }

    static Result run(String[] command, int timeoutSeconds) {
        Process process;
        try {
            process = new ProcessBuilder(command).redirectErrorStream(true).start();
        } catch (IOException exc) {
            return new Result(-1, "לא ניתן להפעיל את " + command[0] + ": " + exc.getMessage(), false);
        }

        StringBuilder output = new StringBuilder();
        Thread reader = new Thread(new StreamReader(process, output));
        reader.setDaemon(true);
        reader.start();

        long deadline = System.currentTimeMillis() + timeoutSeconds * 1000L;
        boolean timedOut = false;
        int exitCode = -1;
        while (true) {
            try {
                exitCode = process.exitValue();
                break;
            } catch (IllegalThreadStateException stillRunning) {
                if (System.currentTimeMillis() >= deadline) {
                    timedOut = true;
                    process.destroy();
                    break;
                }
                try {
                    Thread.sleep(50);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    process.destroy();
                    break;
                }
            }
        }
        try {
            reader.join(2000);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
        synchronized (output) {
            return new Result(exitCode, output.toString(), timedOut);
        }
    }

    private static final class StreamReader implements Runnable {
        private final Process process;
        private final StringBuilder output;

        StreamReader(Process process, StringBuilder output) {
            this.process = process;
            this.output = output;
        }

        @Override
        public void run() {
            BufferedReader reader = null;
            try {
                reader = new BufferedReader(
                        new InputStreamReader(process.getInputStream(), "UTF-8"));
                String line;
                while ((line = reader.readLine()) != null) {
                    synchronized (output) {
                        output.append(line).append('\n');
                    }
                }
            } catch (Exception ignored) {
                // The process was killed or the stream closed; nothing to report.
            } finally {
                if (reader != null) {
                    try {
                        reader.close();
                    } catch (Exception ignored) {
                        // Stream is already gone.
                    }
                }
            }
        }
    }
}
