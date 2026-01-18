package dev.splityosis.cannonscriptsapp.app.util;

import javafx.application.Platform;
import javafx.scene.control.TextArea;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class ConsoleBuffer {
    private final TextArea console;
    private final ConcurrentLinkedQueue<String> queue = new ConcurrentLinkedQueue<>();
    private volatile ScheduledExecutorService es;
    private volatile java.util.concurrent.ScheduledFuture<?> task;
    private final AtomicBoolean pendingFx = new AtomicBoolean(false);
    private volatile boolean running;

    public ConsoleBuffer(TextArea console) { this.console = console; }

    public void start() {
        if (task != null && !task.isCancelled() && es != null && !es.isShutdown()) return;
        running = true;
        if (es == null || es.isShutdown()) {
            es = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "console-flusher"); t.setDaemon(true); return t;
            });
        }
        task = es.scheduleAtFixedRate(this::flushOnce, 16, 16, TimeUnit.MILLISECONDS); // ~60fps
    }

    public void stop() {
        running = false;
        if (task != null) { task.cancel(false); task = null; }
        if (es != null) { es.shutdownNow(); es = null; }
        pendingFx.set(false);
    }

    public void enqueue(String s) {
        if (s != null && !s.isEmpty()) queue.add(s);
    }

    private void flushOnce() {
        if (!running) return;
        if (queue.isEmpty()) return;
        if (!pendingFx.compareAndSet(false, true)) return;

        // drain a fair chunk off-thread, then do a single FX append
        StringBuilder sb = new StringBuilder(8192);
        String part; int count = 0;
        while ((part = queue.poll()) != null && count++ < 500) sb.append(part);

        final String out = sb.toString();
        Platform.runLater(() -> {
            try { console.appendText(out); } finally { pendingFx.set(false); }
        });
    }

    public void flushNow() {
        StringBuilder sb = new StringBuilder(4096);
        String part;
        while ((part = queue.poll()) != null) sb.append(part);
        String out = sb.toString();
        if (out.isEmpty()) return;
        if (javafx.application.Platform.isFxApplicationThread()) {
            console.appendText(out);
        } else {
            javafx.application.Platform.runLater(() -> console.appendText(out));
        }
    }
}
