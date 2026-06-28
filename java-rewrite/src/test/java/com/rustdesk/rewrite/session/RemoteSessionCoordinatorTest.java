package com.rustdesk.rewrite.session;

import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.workspace.WorkspaceProfile;

import java.util.ArrayList;
import java.util.List;

public final class RemoteSessionCoordinatorTest {
    public static void main(String[] args) {
        startsNewSessionForFirstOpen();
        reusesAliveSessionForSameProfile();
        replacesClosedSessionForSameProfile();
        closesOneActiveSessionByProfileId();
        closesAndClearsActiveSessions();
    }

    private static void startsNewSessionForFirstOpen() {
        RecordingStarter starter = new RecordingStarter();
        RemoteSessionCoordinator coordinator = new RemoteSessionCoordinator(starter);
        WorkspaceProfile profile = profile("windows-vm-130");

        ActiveRemoteSession session = coordinator.open(profile);

        TestSupport.assertEquals("windows-vm-130", session.profile().id(), "profile id");
        TestSupport.assertEquals("172.16.192.130:21118", session.connectionTarget(), "connection target");
        TestSupport.assertEquals(1, starter.startCount(), "start count");
    }

    private static void closesOneActiveSessionByProfileId() {
        RecordingStarter starter = new RecordingStarter();
        RemoteSessionCoordinator coordinator = new RemoteSessionCoordinator(starter);
        ActiveRemoteSession first = coordinator.open(profile("windows-vm-130"));
        ActiveRemoteSession second = coordinator.open(profile("windows-vm-131"));

        boolean closed = coordinator.close("windows-vm-130");

        TestSupport.assertTrue(closed, "session closed");
        TestSupport.assertFalse(first.isAlive(), "first session closed");
        TestSupport.assertTrue(second.isAlive(), "second session still alive");
        TestSupport.assertFalse(coordinator.activeSessions().containsKey("windows-vm-130"), "closed session removed");
        TestSupport.assertTrue(coordinator.activeSessions().containsKey("windows-vm-131"), "other session retained");
        TestSupport.assertFalse(coordinator.close("missing"), "missing session close");
    }

    private static void reusesAliveSessionForSameProfile() {
        RecordingStarter starter = new RecordingStarter();
        RemoteSessionCoordinator coordinator = new RemoteSessionCoordinator(starter);
        WorkspaceProfile profile = profile("windows-vm-130");

        ActiveRemoteSession first = coordinator.open(profile);
        ActiveRemoteSession second = coordinator.open(profile);

        TestSupport.assertSame(first, second, "same session");
        TestSupport.assertEquals(1, starter.startCount(), "start count");
    }

    private static void replacesClosedSessionForSameProfile() {
        RecordingStarter starter = new RecordingStarter();
        RemoteSessionCoordinator coordinator = new RemoteSessionCoordinator(starter);
        WorkspaceProfile profile = profile("windows-vm-130");

        ActiveRemoteSession first = coordinator.open(profile);
        first.handle().close();
        ActiveRemoteSession second = coordinator.open(profile);

        TestSupport.assertNotSame(first, second, "new session");
        TestSupport.assertEquals(2, starter.startCount(), "start count");
        TestSupport.assertEquals(1, coordinator.activeSessions().size(), "active sessions");
    }

    private static void closesAndClearsActiveSessions() {
        RecordingStarter starter = new RecordingStarter();
        RemoteSessionCoordinator coordinator = new RemoteSessionCoordinator(starter);
        ActiveRemoteSession first = coordinator.open(profile("windows-vm-130"));
        ActiveRemoteSession second = coordinator.open(profile("windows-vm-131"));

        coordinator.close();

        TestSupport.assertFalse(first.isAlive(), "first session closed");
        TestSupport.assertFalse(second.isAlive(), "second session closed");
        TestSupport.assertEquals(0, coordinator.activeSessions().size(), "active sessions cleared");
    }

    private static WorkspaceProfile profile(String id) {
        return WorkspaceProfile.direct(id, "Windows VM 130", "172.16.192.130");
    }

    private static final class RecordingStarter implements RemoteSessionStarter {
        private final List<WorkspaceProfile> startedProfiles = new ArrayList<>();

        @Override
        public RemoteSessionHandle start(WorkspaceProfile profile) {
            startedProfiles.add(profile);
            return new InMemoryRemoteSessionHandle();
        }

        int startCount() {
            return startedProfiles.size();
        }
    }
}
