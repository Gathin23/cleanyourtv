package com.lionlev.tv.capacity;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

/** Reads diagnostic services as this app's UID, never as root/shell. Bounded output and lifetime. */
final class DiagnosticSource implements AutoCloseable {
    private volatile Process running;
    private volatile boolean closed;

    String dump(String service, String... arguments) throws Exception {
        if (closed) throw new IOException("Stopped");
        List<String> command = new ArrayList<>(Arrays.asList("/system/bin/dumpsys", "-t", "3", service));
        command.addAll(Arrays.asList(arguments));
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        running = process;
        if (closed) { process.destroy(); throw new IOException("Stopped"); }
        FutureTask<String> output = new FutureTask<>(() -> {
            try (InputStream in = process.getInputStream(); ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[4096];
                for (int n; (n = in.read(buffer)) != -1;) {
                    if (bytes.size() + n > 2 * 1024 * 1024) throw new IOException("Diagnostic output too large");
                    bytes.write(buffer, 0, n);
                }
                return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
            }
        });
        Thread reader = new Thread(output, "capacity-diagnostic-read");
        reader.setDaemon(true);
        reader.start();
        try {
            if (!process.waitFor(4, TimeUnit.SECONDS)) throw new IOException("Diagnostic timeout");
            return completedOutput(output.get(1, TimeUnit.SECONDS));
        } finally {
            process.destroy();
            output.cancel(true);
            if (running == process) running = null;
        }
    }

    static String completedOutput(String text) throws IOException {
        if (text.contains(" DUMP TIMEOUT (")) throw new IOException("Diagnostic service timeout");
        return text;
    }

    @Override public void close() {
        closed = true;
        Process process = running;
        if (process != null) process.destroy();
    }
}
