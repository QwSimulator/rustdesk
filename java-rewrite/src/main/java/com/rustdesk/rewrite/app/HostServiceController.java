package com.rustdesk.rewrite.app;

import java.io.IOException;

public interface HostServiceController extends AutoCloseable {
    void start() throws IOException, InterruptedException;

    boolean isRunning();

    int port();

    @Override
    void close() throws IOException, InterruptedException;
}
