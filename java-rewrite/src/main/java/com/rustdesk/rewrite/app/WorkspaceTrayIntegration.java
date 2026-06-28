package com.rustdesk.rewrite.app;

import java.io.IOException;

public interface WorkspaceTrayIntegration {
    boolean isSupported();

    void install(WorkspaceTrayMenu menu) throws IOException;

    void remove();
}
