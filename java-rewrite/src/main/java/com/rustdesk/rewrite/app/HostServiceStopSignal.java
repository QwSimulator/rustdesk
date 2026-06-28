package com.rustdesk.rewrite.app;

@FunctionalInterface
public interface HostServiceStopSignal {
    void awaitStop() throws InterruptedException;
}
