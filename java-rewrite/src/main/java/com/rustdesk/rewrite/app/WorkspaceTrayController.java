package com.rustdesk.rewrite.app;

import java.io.IOException;

public final class WorkspaceTrayController implements AutoCloseable {
    private static final String TOOLTIP = "RustDesk Java Rewrite";

    private final WorkspaceTrayIntegration tray;
    private final Runnable showWindow;
    private final AutoCloseable application;
    private boolean installed;

    public WorkspaceTrayController(
            WorkspaceTrayIntegration tray,
            Runnable showWindow,
            AutoCloseable application) {
        if (tray == null) {
            throw new IllegalArgumentException("tray is required");
        }
        if (showWindow == null) {
            throw new IllegalArgumentException("showWindow is required");
        }
        if (application == null) {
            throw new IllegalArgumentException("application is required");
        }
        this.tray = tray;
        this.showWindow = showWindow;
        this.application = application;
    }

    public boolean install() throws IOException {
        if (!tray.isSupported()) {
            return false;
        }
        tray.install(new WorkspaceTrayMenu(TOOLTIP, showWindow, this::exitApplication));
        installed = true;
        return true;
    }

    @Override
    public void close() {
        if (installed) {
            tray.remove();
            installed = false;
        }
    }

    private void exitApplication() {
        close();
        try {
            application.close();
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while closing Java rewrite app", error);
        } catch (Exception error) {
            throw new IllegalStateException("Failed to close Java rewrite app", error);
        }
    }
}
