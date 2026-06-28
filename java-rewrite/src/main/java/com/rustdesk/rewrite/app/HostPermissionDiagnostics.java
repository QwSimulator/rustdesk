package com.rustdesk.rewrite.app;

import java.io.IOException;

@FunctionalInterface
public interface HostPermissionDiagnostics {
    void checkHostCapabilities() throws IOException;

    static HostPermissionDiagnostics none() {
        return () -> {
        };
    }
}
