package com.rustdesk.rewrite.server;

import java.io.IOException;

@FunctionalInterface
public interface IncomingDirectSessionHandler {
    void handle(IncomingDirectSession session) throws IOException;
}
