package com.rustdesk.rewrite.server;

import com.rustdesk.rewrite.config.DirectAccessSettings;
import com.rustdesk.rewrite.config.DirectAccessSettingsRepository;

import java.io.IOException;
import java.net.InetAddress;
import java.util.Set;

public final class DirectAccessController implements AutoCloseable {
    private final DirectAccessSettingsRepository settingsRepository;
    private final InetAddress bindAddress;
    private final IncomingDirectSessionAuthorizer authorizer;
    private final IncomingDirectSessionHandler handler;
    private DirectAccessServer server;
    private int activePort;
    private String activeAccessToken = "";
    private Set<String> activeAllowedProfileIds = Set.of();

    public DirectAccessController(
            DirectAccessSettingsRepository settingsRepository,
            InetAddress bindAddress,
            IncomingDirectSessionHandler handler) {
        this(settingsRepository, bindAddress, IncomingDirectSessionAuthorizer.allowAll(), handler);
    }

    public DirectAccessController(
            DirectAccessSettingsRepository settingsRepository,
            InetAddress bindAddress,
            IncomingDirectSessionAuthorizer authorizer,
            IncomingDirectSessionHandler handler) {
        if (settingsRepository == null) {
            throw new IllegalArgumentException("settingsRepository is required");
        }
        if (bindAddress == null) {
            throw new IllegalArgumentException("bindAddress is required");
        }
        if (authorizer == null) {
            throw new IllegalArgumentException("authorizer is required");
        }
        if (handler == null) {
            throw new IllegalArgumentException("handler is required");
        }
        this.settingsRepository = settingsRepository;
        this.bindAddress = bindAddress;
        this.authorizer = authorizer;
        this.handler = handler;
    }

    public boolean applySettings() throws IOException, InterruptedException {
        DirectAccessSettings settings = settingsRepository.load();
        if (!settings.enabled()) {
            boolean changed = server != null;
            stopServer();
            return changed;
        }
        Set<String> allowedProfileIds = Set.copyOf(settings.allowedProfileIds());
        if (server != null
                && server.isRunning()
                && activePort == settings.port()
                && activeAccessToken.equals(settings.accessToken())
                && activeAllowedProfileIds.equals(allowedProfileIds)) {
            return false;
        }

        if (server != null && activePort != settings.port()) {
            DirectAccessServer replacement = DirectAccessServer.start(
                    bindAddress,
                    settings.port(),
                    settings.accessToken(),
                    authorizerFor(allowedProfileIds),
                    handler);
            stopServer();
            server = replacement;
            activePort = settings.port();
            activeAccessToken = settings.accessToken();
            activeAllowedProfileIds = allowedProfileIds;
            return true;
        }

        stopServer();
        server = DirectAccessServer.start(
                bindAddress,
                settings.port(),
                settings.accessToken(),
                authorizerFor(allowedProfileIds),
                handler);
        activePort = settings.port();
        activeAccessToken = settings.accessToken();
        activeAllowedProfileIds = allowedProfileIds;
        return true;
    }

    public boolean isRunning() {
        return server != null && server.isRunning();
    }

    public int port() {
        if (server == null) {
            return 0;
        }
        return server.port();
    }

    private void stopServer() throws IOException, InterruptedException {
        if (server != null) {
            server.close();
            server = null;
            activePort = 0;
            activeAccessToken = "";
            activeAllowedProfileIds = Set.of();
        }
    }

    private IncomingDirectSessionAuthorizer authorizerFor(Set<String> allowedProfileIds) {
        return clientHello -> {
            if (!allowedProfileIds.isEmpty() && !allowedProfileIds.contains(clientHello.profileId())) {
                return false;
            }
            return authorizer.authorize(clientHello);
        };
    }

    @Override
    public void close() throws IOException, InterruptedException {
        stopServer();
    }
}
