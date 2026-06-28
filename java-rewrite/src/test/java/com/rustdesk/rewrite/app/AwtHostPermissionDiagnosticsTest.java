package com.rustdesk.rewrite.app;

import com.rustdesk.rewrite.net.TestSupport;

import java.io.IOException;

public final class AwtHostPermissionDiagnosticsTest {
    public static void main(String[] args) throws IOException {
        successfulProbesPassDiagnostics();
        failingProbesAreReportedWithGuidance();
    }

    private static void successfulProbesPassDiagnostics() throws IOException {
        AwtHostPermissionDiagnostics diagnostics = new AwtHostPermissionDiagnostics(
                () -> {
                },
                () -> {
                },
                () -> {
                });

        diagnostics.checkHostCapabilities();
    }

    private static void failingProbesAreReportedWithGuidance() {
        AwtHostPermissionDiagnostics diagnostics = new AwtHostPermissionDiagnostics(
                () -> {
                    throw new IllegalStateException("screen denied");
                },
                () -> {
                    throw new IOException("input denied");
                },
                () -> {
                    throw new IllegalStateException("clipboard denied");
                });

        IOException error = null;
        try {
            diagnostics.checkHostCapabilities();
        } catch (IOException thrown) {
            error = thrown;
        }

        TestSupport.assertTrue(error != null, "diagnostics error");
        TestSupport.assertTrue(error.getMessage().contains("Screen capture"), "screen capture issue");
        TestSupport.assertTrue(error.getMessage().contains("Screen Recording"), "screen recording guidance");
        TestSupport.assertTrue(error.getMessage().contains("Input control"), "input control issue");
        TestSupport.assertTrue(error.getMessage().contains("Accessibility"), "accessibility guidance");
        TestSupport.assertTrue(error.getMessage().contains("Clipboard"), "clipboard issue");
    }
}
