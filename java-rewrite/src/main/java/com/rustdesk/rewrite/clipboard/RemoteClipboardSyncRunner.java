package com.rustdesk.rewrite.clipboard;

import com.rustdesk.rewrite.session.RemoteDesktopChannel;
import com.rustdesk.rewrite.session.RemoteSessionHandle;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class RemoteClipboardSyncRunner {
    public static final int DEFAULT_POLL_INTERVAL_MILLIS = 500;

    private final LocalClipboardTextSource source;
    private final int pollIntervalMillis;
    private final List<RemoteClipboardPublisher> publishers = new CopyOnWriteArrayList<>();

    public RemoteClipboardSyncRunner(LocalClipboardTextSource source) {
        this(source, DEFAULT_POLL_INTERVAL_MILLIS);
    }

    public RemoteClipboardSyncRunner(
            LocalClipboardTextSource source,
            int pollIntervalMillis) {
        if (source == null) {
            throw new IllegalArgumentException("source is required");
        }
        if (pollIntervalMillis < 1) {
            throw new IllegalArgumentException("pollIntervalMillis must be positive");
        }
        this.source = source;
        this.pollIntervalMillis = pollIntervalMillis;
    }

    public void start(RemoteSessionHandle handle, String threadName) {
        if (handle == null) {
            throw new IllegalArgumentException("handle is required");
        }
        if (threadName == null || threadName.isBlank()) {
            throw new IllegalArgumentException("threadName is required");
        }
        RemoteClipboardPublisher sessionPublisher = new RemoteClipboardPublisher(
                source,
                new RemoteClipboardSender(new RemoteDesktopChannel(handle)));
        publishers.add(sessionPublisher);
        Thread thread = new Thread(() -> publishUntilClosed(handle, sessionPublisher), threadName);
        thread.setDaemon(true);
        thread.start();
    }

    public void rememberRemoteText(String text) {
        for (RemoteClipboardPublisher publisher : publishers) {
            publisher.rememberRemoteText(text);
        }
    }

    private void publishUntilClosed(RemoteSessionHandle handle, RemoteClipboardPublisher sessionPublisher) {
        try {
            while (handle.isAlive()) {
                sessionPublisher.publishIfChanged();
                Thread.sleep(pollIntervalMillis);
            }
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
        } catch (IOException | RuntimeException error) {
            handle.close();
        } finally {
            publishers.remove(sessionPublisher);
        }
    }
}
