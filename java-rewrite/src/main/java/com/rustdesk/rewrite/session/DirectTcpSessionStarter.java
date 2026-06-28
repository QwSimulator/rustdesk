package com.rustdesk.rewrite.session;

import com.rustdesk.rewrite.protocol.DirectSessionHandshake;
import com.rustdesk.rewrite.protocol.DirectSessionClientHello;
import com.rustdesk.rewrite.workspace.WorkspaceProfile;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;

public final class DirectTcpSessionStarter implements RemoteSessionStarter {
    private final int connectTimeoutMillis;
    private final String accessToken;
    private final boolean useProfileAccessToken;

    public DirectTcpSessionStarter(int connectTimeoutMillis) {
        if (connectTimeoutMillis < 1) {
            throw new IllegalArgumentException("connectTimeoutMillis must be positive");
        }
        this.connectTimeoutMillis = connectTimeoutMillis;
        this.accessToken = "";
        this.useProfileAccessToken = true;
    }

    public DirectTcpSessionStarter(int connectTimeoutMillis, String accessToken) {
        if (connectTimeoutMillis < 1) {
            throw new IllegalArgumentException("connectTimeoutMillis must be positive");
        }
        this.connectTimeoutMillis = connectTimeoutMillis;
        this.accessToken = accessToken == null ? "" : accessToken.trim();
        this.useProfileAccessToken = false;
    }

    @Override
    public RemoteSessionHandle start(WorkspaceProfile profile) {
        Socket socket = new Socket();
        try {
            socket.connect(
                    new InetSocketAddress(profile.address().host(), profile.address().port()),
                    connectTimeoutMillis);
            socket.setTcpNoDelay(true);
            socket.setSoTimeout(connectTimeoutMillis);
            SocketRemoteSessionHandle handle = new SocketRemoteSessionHandle(socket);
            String sessionAccessToken = sessionAccessToken(profile);
            byte[] clientHello = DirectSessionHandshake.clientHello(profile, sessionAccessToken);
            DirectSessionClientHello parsedHello = DirectSessionHandshake.parseClientHello(clientHello);
            handle.sendFrame(clientHello);
            DirectSessionHandshake.requirePeerAccepted(handle.readFrame());
            socket.setSoTimeout(0);
            return SecureRemoteSessionHandle.wrap(handle, sessionAccessToken, parsedHello);
        } catch (IOException error) {
            try {
                socket.close();
            } catch (IOException closeError) {
                error.addSuppressed(closeError);
            }
            throw new IllegalStateException("Failed to connect direct TCP endpoint " + profile.connectionTarget(), error);
        }
    }

    private String sessionAccessToken(WorkspaceProfile profile) {
        if (useProfileAccessToken) {
            return profile.accessToken();
        }
        return accessToken;
    }
}
