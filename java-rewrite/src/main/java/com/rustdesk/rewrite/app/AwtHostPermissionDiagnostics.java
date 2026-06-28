package com.rustdesk.rewrite.app;

import com.rustdesk.rewrite.clipboard.AwtClipboard;
import com.rustdesk.rewrite.input.AwtRemoteInputController;
import com.rustdesk.rewrite.screen.AwtScreenCaptureSource;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class AwtHostPermissionDiagnostics implements HostPermissionDiagnostics {
    private final CapabilityProbe screenCaptureProbe;
    private final CapabilityProbe inputControlProbe;
    private final CapabilityProbe clipboardProbe;

    public AwtHostPermissionDiagnostics() {
        this(
                () -> AwtScreenCaptureSource.fullScreen().capture(),
                AwtRemoteInputController::createDefault,
                AwtClipboard::systemClipboard);
    }

    AwtHostPermissionDiagnostics(
            CapabilityProbe screenCaptureProbe,
            CapabilityProbe inputControlProbe,
            CapabilityProbe clipboardProbe) {
        if (screenCaptureProbe == null) {
            throw new IllegalArgumentException("screenCaptureProbe is required");
        }
        if (inputControlProbe == null) {
            throw new IllegalArgumentException("inputControlProbe is required");
        }
        if (clipboardProbe == null) {
            throw new IllegalArgumentException("clipboardProbe is required");
        }
        this.screenCaptureProbe = screenCaptureProbe;
        this.inputControlProbe = inputControlProbe;
        this.clipboardProbe = clipboardProbe;
    }

    @Override
    public void checkHostCapabilities() throws IOException {
        List<String> issues = new ArrayList<>();
        check("Screen capture", "grant Screen Recording permission", screenCaptureProbe, issues);
        check("Input control", "grant Accessibility permission", inputControlProbe, issues);
        check("Clipboard", "allow clipboard access", clipboardProbe, issues);
        if (!issues.isEmpty()) {
            throw new IOException("Host permissions unavailable: " + String.join("; ", issues));
        }
    }

    private static void check(String capability, String guidance, CapabilityProbe probe, List<String> issues) {
        try {
            probe.check();
        } catch (Exception error) {
            issues.add(capability + " failed (" + error.getMessage() + "); " + guidance);
        }
    }

    @FunctionalInterface
    interface CapabilityProbe {
        void check() throws Exception;
    }
}
