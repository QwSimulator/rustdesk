package com.rustdesk.rewrite.server;

import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.protocol.DirectSessionHandshake;
import com.rustdesk.rewrite.session.InMemoryRemoteSessionHandle;
import com.rustdesk.rewrite.workspace.WorkspaceProfile;

import java.io.IOException;

public final class IncomingDirectSessionRegistryTest {
    public static void main(String[] args) throws IOException {
        recordsIncomingSessionsInOrder();
        closeAtClosesOneRecordedSession();
        closeClosesRecordedSessions();
    }

    private static void recordsIncomingSessionsInOrder() throws IOException {
        IncomingDirectSessionRegistry registry = new IncomingDirectSessionRegistry();

        registry.handle(session("vm-a"));
        registry.handle(session("vm-b"));

        TestSupport.assertEquals(2, registry.sessionCount(), "session count");
        TestSupport.assertEquals("vm-a", registry.sessions().get(0).clientHelloData().profileId(), "first profile");
        TestSupport.assertEquals("vm-b", registry.sessions().get(1).clientHelloData().profileId(), "second profile");
    }

    private static void closeAtClosesOneRecordedSession() throws IOException {
        IncomingDirectSessionRegistry registry = new IncomingDirectSessionRegistry();
        InMemoryRemoteSessionHandle first = new InMemoryRemoteSessionHandle();
        InMemoryRemoteSessionHandle second = new InMemoryRemoteSessionHandle();
        registry.handle(new IncomingDirectSession(
                DirectSessionHandshake.clientHello(WorkspaceProfile.direct("vm-a", "VM A", "127.0.0.1:21118")),
                first));
        registry.handle(new IncomingDirectSession(
                DirectSessionHandshake.clientHello(WorkspaceProfile.direct("vm-b", "VM B", "127.0.0.1:21118")),
                second));

        IncomingDirectSession closed = registry.closeAt(0);

        TestSupport.assertEquals("vm-a", closed.clientHelloData().profileId(), "closed session profile");
        TestSupport.assertFalse(first.isAlive(), "first session closed");
        TestSupport.assertTrue(second.isAlive(), "second session alive");
        TestSupport.assertEquals(1, registry.sessionCount(), "remaining count");
        TestSupport.assertEquals("vm-b", registry.sessions().get(0).clientHelloData().profileId(), "remaining profile");
        TestSupport.assertThrows(
                IndexOutOfBoundsException.class,
                () -> registry.closeAt(1),
                "unknown incoming session index");
    }

    private static void closeClosesRecordedSessions() throws IOException {
        IncomingDirectSessionRegistry registry = new IncomingDirectSessionRegistry();
        InMemoryRemoteSessionHandle handle = new InMemoryRemoteSessionHandle();
        registry.handle(new IncomingDirectSession(
                DirectSessionHandshake.clientHello(WorkspaceProfile.direct("vm-a", "VM A", "127.0.0.1:21118")),
                handle));

        registry.closeAll();

        TestSupport.assertFalse(handle.isAlive(), "recorded session closed");
        TestSupport.assertEquals(0, registry.sessionCount(), "registry cleared");
    }

    private static IncomingDirectSession session(String profileId) {
        return new IncomingDirectSession(
                DirectSessionHandshake.clientHello(WorkspaceProfile.direct(profileId, profileId, "127.0.0.1:21118")),
                new InMemoryRemoteSessionHandle());
    }
}
