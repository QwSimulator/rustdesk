package com.rustdesk.rewrite.server;

import com.rustdesk.rewrite.protocol.DirectSessionClientHello;

import java.io.IOException;

@FunctionalInterface
public interface IncomingDirectSessionAuthorizer {
    boolean authorize(DirectSessionClientHello clientHello) throws IOException;

    static IncomingDirectSessionAuthorizer allowAll() {
        return clientHello -> true;
    }
}
