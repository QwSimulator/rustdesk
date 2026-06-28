package com.rustdesk.rewrite.server;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class IncomingDirectSessionRegistry implements IncomingDirectSessionHandler {
    private final List<IncomingDirectSession> sessions = new CopyOnWriteArrayList<>();

    @Override
    public void handle(IncomingDirectSession session) {
        if (session == null) {
            throw new IllegalArgumentException("session is required");
        }
        sessions.add(session);
    }

    public int sessionCount() {
        return sessions.size();
    }

    public List<IncomingDirectSession> sessions() {
        return List.copyOf(sessions);
    }

    public IncomingDirectSession closeAt(int index) throws IOException {
        IncomingDirectSession session = sessions.remove(index);
        closeSession(session);
        return session;
    }

    public boolean close(IncomingDirectSession session) throws IOException {
        if (session == null) {
            throw new IllegalArgumentException("session is required");
        }
        if (!sessions.remove(session)) {
            return false;
        }
        closeSession(session);
        return true;
    }

    public void closeAll() throws IOException {
        IOException closeError = null;
        for (IncomingDirectSession session : sessions) {
            try {
                closeSession(session);
            } catch (IOException error) {
                if (closeError == null) {
                    closeError = error;
                } else {
                    closeError.addSuppressed(error);
                }
            }
        }
        sessions.clear();
        if (closeError != null) {
            throw closeError;
        }
    }

    private static void closeSession(IncomingDirectSession session) throws IOException {
        if (session.handle().isAlive()) {
            try {
                session.handle().close();
            } catch (IllegalStateException error) {
                throw new IOException("Failed to close incoming direct session", error);
            }
        }
    }
}
