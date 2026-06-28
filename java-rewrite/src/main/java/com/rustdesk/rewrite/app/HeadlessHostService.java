package com.rustdesk.rewrite.app;

import java.io.IOException;

public final class HeadlessHostService {
    private final HostServiceController controller;
    private final HostPermissionDiagnostics diagnostics;

    public HeadlessHostService(HostServiceController controller) {
        this(controller, HostPermissionDiagnostics.none());
    }

    public HeadlessHostService(HostServiceController controller, HostPermissionDiagnostics diagnostics) {
        if (controller == null) {
            throw new IllegalArgumentException("controller is required");
        }
        if (diagnostics == null) {
            throw new IllegalArgumentException("diagnostics is required");
        }
        this.controller = controller;
        this.diagnostics = diagnostics;
    }

    public void runUntilStopped(HostServiceStopSignal stopSignal) throws IOException, InterruptedException {
        if (stopSignal == null) {
            throw new IllegalArgumentException("stopSignal is required");
        }
        diagnostics.checkHostCapabilities();
        controller.start();
        try {
            if (!controller.isRunning()) {
                throw new IOException("Direct IP access is disabled; headless host service is not listening");
            }
            stopSignal.awaitStop();
        } finally {
            controller.close();
        }
    }
}
