package com.rustdesk.rewrite.server;

import com.rustdesk.rewrite.protocol.DirectSessionClientHello;
import com.rustdesk.rewrite.protocol.DirectSessionHandshake;
import com.rustdesk.rewrite.session.RemoteSessionHandle;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

public record IncomingDirectSession(byte[] clientHello, RemoteSessionHandle handle) {
    public IncomingDirectSession {
        if (clientHello == null) {
            throw new IllegalArgumentException("clientHello is required");
        }
        if (handle == null) {
            throw new IllegalArgumentException("handle is required");
        }
        clientHello = clientHello.clone();
    }

    @Override
    public byte[] clientHello() {
        return clientHello.clone();
    }

    public String clientHelloText() {
        return new String(clientHello, StandardCharsets.UTF_8);
    }

    public DirectSessionClientHello clientHelloData() throws IOException {
        return DirectSessionHandshake.parseClientHello(clientHello);
    }
}
