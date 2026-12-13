package com.github.uiautomator2.stub;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Runs one shell command as the server's own user (shell, the same user adb shell uses) and returns its result.
 * Only reachable when the server was started with a token (see {@link AccessGuard}).
 */
public class ShellRunner {
    private static final int MAX_OUTPUT_BYTES = 4 * 1024 * 1024;

    public Map<String, Object> run(String command, int timeoutSeconds) throws IOException, InterruptedException {
        if (command == null || command.isEmpty()) {
            throw new IllegalArgumentException("command is required");
        }
        if (timeoutSeconds < 1 || timeoutSeconds > 600) {
            throw new IllegalArgumentException("timeoutSeconds must be between 1 and 600");
        }
        Process process = new ProcessBuilder("sh", "-c", command).start();
        process.getOutputStream().close();
        StreamCollector stdout = new StreamCollector(process.getInputStream());
        StreamCollector stderr = new StreamCollector(process.getErrorStream());
        stdout.start();
        stderr.start();

        ProcessWaiter waiter = new ProcessWaiter(process);
        waiter.start();
        waiter.join(timeoutSeconds * 1000L);
        boolean timedOut = waiter.isAlive();
        if (timedOut) {
            process.destroy();
            waiter.join(2000);
        }
        stdout.join(2000);
        stderr.join(2000);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("exitCode", timedOut ? -1 : waiter.exitCode);
        result.put("timedOut", timedOut);
        result.put("stdout", stdout.text());
        result.put("stderr", stderr.text());
        return result;
    }

    private static class ProcessWaiter extends Thread {
        private final Process process;
        private volatile int exitCode = -1;

        ProcessWaiter(Process process) {
            this.process = process;
        }

        @Override
        public void run() {
            try {
                exitCode = process.waitFor();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private static class StreamCollector extends Thread {
        private final InputStream input;
        private final ByteArrayOutputStream output = new ByteArrayOutputStream();

        StreamCollector(InputStream input) {
            this.input = input;
        }

        @Override
        public void run() {
            byte[] buffer = new byte[8192];
            try {
                int read;
                while ((read = input.read(buffer)) != -1) {
                    if (output.size() < MAX_OUTPUT_BYTES) {
                        output.write(buffer, 0, Math.min(read, MAX_OUTPUT_BYTES - output.size()));
                    }
                }
            } catch (IOException ignored) {
                // the process was destroyed or closed its stream
            }
        }

        String text() {
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
