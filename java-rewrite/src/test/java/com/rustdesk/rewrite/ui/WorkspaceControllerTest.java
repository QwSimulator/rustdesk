package com.rustdesk.rewrite.ui;

import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.session.ActiveRemoteSession;
import com.rustdesk.rewrite.session.InMemoryRemoteSessionHandle;
import com.rustdesk.rewrite.session.RemoteSessionHandle;
import com.rustdesk.rewrite.session.RemoteSessionStarter;
import com.rustdesk.rewrite.workspace.WorkspaceApplicationService;
import com.rustdesk.rewrite.workspace.WorkspaceProfile;
import com.rustdesk.rewrite.workspace.WorkspaceProfileRepository;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class WorkspaceControllerTest {
    public static void main(String[] args) throws IOException {
        initializeLoadsProfilesIntoPanel();
        panelProfileSubmissionSavesAndRefreshesProfiles();
        panelProfileDeleteRemovesProfileAndRefreshesProfiles();
        panelSelectionOpensSessionThroughService();
        panelSelectionShowsErrorWhenStarterFails();
        panelSelectionShowsErrorWhenSessionBindingFails();
        panelDisconnectClosesActiveSession();
        panelSelectionNotifiesStartedSession();
    }

    private static void panelSelectionShowsErrorWhenStarterFails() throws IOException {
        WorkspacePanel panel = new WorkspacePanel();
        WorkspaceApplicationService service = new WorkspaceApplicationService(
                new InMemoryProfileRepository(List.of(WorkspaceProfile.direct("vm-a", "VM A", "10.0.0.10"))),
                new FailingStarter());
        WorkspaceController controller = new WorkspaceController(panel, service);
        controller.initialize();

        panel.selectProfile("vm-a");

        TestSupport.assertEquals(
                "打开远程桌面失败: connection refused",
                panel.statusText(),
                "open failure status");
    }

    private static void panelSelectionShowsErrorWhenSessionBindingFails() throws IOException {
        WorkspacePanel panel = new WorkspacePanel();
        CapturingStarter starter = new CapturingStarter();
        WorkspaceApplicationService service = new WorkspaceApplicationService(
                new InMemoryProfileRepository(List.of(WorkspaceProfile.direct("vm-a", "VM A", "10.0.0.10"))),
                starter);
        WorkspaceController controller = new WorkspaceController(panel, service, session -> {
            throw new IllegalStateException("binding failed");
        });
        controller.initialize();

        panel.selectProfile("vm-a");

        TestSupport.assertEquals(
                "打开远程桌面失败: binding failed",
                panel.statusText(),
                "binding failure status");
        TestSupport.assertTrue(starter.lastHandle != null, "session handle created before binding failure");
        TestSupport.assertFalse(starter.lastHandle.isAlive(), "session handle closed after binding failure");
        TestSupport.assertFalse(service.closeSession("vm-a"), "failed session removed from active sessions");
    }

    private static void panelProfileDeleteRemovesProfileAndRefreshesProfiles() throws IOException {
        WorkspacePanel panel = new WorkspacePanel();
        WorkspaceApplicationService service = serviceWithProfiles(new ArrayList<>(List.of(
                WorkspaceProfile.direct("vm-a", "VM A", "10.0.0.10"),
                WorkspaceProfile.direct("vm-b", "VM B", "10.0.0.11"))));
        WorkspaceController controller = new WorkspaceController(panel, service);
        controller.initialize();

        panel.showWorkspaceProfile(WorkspaceProfile.direct("vm-a", "VM A", "10.0.0.10"));
        panel.deleteWorkspaceProfile();

        TestSupport.assertEquals(1, panel.profileCount(), "profile count after delete");
        TestSupport.assertEquals("VM B", panel.profileNameAt(0), "remaining profile shown");
        TestSupport.assertEquals("已删除 vm-a", panel.statusText(), "deleted status");
    }

    private static void panelDisconnectClosesActiveSession() throws IOException {
        WorkspacePanel panel = new WorkspacePanel();
        WorkspaceApplicationService service = serviceWithProfiles(List.of(
                WorkspaceProfile.direct("vm-a", "VM A", "10.0.0.10")));
        WorkspaceController controller = new WorkspaceController(panel, service);
        controller.initialize();

        panel.selectProfile("vm-a");
        panel.disconnectWorkspaceProfile();

        TestSupport.assertEquals("已断开 vm-a", panel.statusText(), "disconnected status");
    }

    private static void panelProfileSubmissionSavesAndRefreshesProfiles() throws IOException {
        WorkspacePanel panel = new WorkspacePanel();
        WorkspaceApplicationService service = serviceWithProfiles(new ArrayList<>(List.of(
                WorkspaceProfile.direct("vm-a", "VM A", "10.0.0.10"))));
        WorkspaceController controller = new WorkspaceController(panel, service);
        controller.initialize();

        panel.submitWorkspaceProfile("vm-b", "VM B", "10.0.0.11", "secret-code");

        TestSupport.assertEquals(2, panel.profileCount(), "profile count after save");
        TestSupport.assertEquals("VM B", panel.profileNameAt(1), "saved profile shown");
        TestSupport.assertEquals("已保存 VM B (10.0.0.11:21118)", panel.statusText(), "saved status");
    }

    private static void initializeLoadsProfilesIntoPanel() throws IOException {
        WorkspacePanel panel = new WorkspacePanel();
        WorkspaceApplicationService service = serviceWithProfiles(List.of(
                WorkspaceProfile.direct("vm-a", "VM A", "10.0.0.10"),
                WorkspaceProfile.direct("vm-b", "VM B", "10.0.0.11")));
        WorkspaceController controller = new WorkspaceController(panel, service);

        controller.initialize();

        TestSupport.assertEquals(2, panel.profileCount(), "profile count");
        TestSupport.assertEquals("VM A", panel.profileNameAt(0), "first profile");
        TestSupport.assertEquals("VM B", panel.profileNameAt(1), "second profile");
    }

    private static void panelSelectionOpensSessionThroughService() throws IOException {
        WorkspacePanel panel = new WorkspacePanel();
        WorkspaceApplicationService service = serviceWithProfiles(List.of(
                WorkspaceProfile.direct("vm-a", "VM A", "10.0.0.10"),
                WorkspaceProfile.direct("vm-b", "VM B", "10.0.0.11")));
        WorkspaceController controller = new WorkspaceController(panel, service);
        controller.initialize();

        panel.selectProfile("vm-b");

        TestSupport.assertEquals("已连接 VM B (10.0.0.11:21118)", panel.statusText(), "status");
    }

    private static void panelSelectionNotifiesStartedSession() throws IOException {
        WorkspacePanel panel = new WorkspacePanel();
        WorkspaceApplicationService service = serviceWithProfiles(List.of(
                WorkspaceProfile.direct("vm-a", "VM A", "10.0.0.10")));
        List<ActiveRemoteSession> startedSessions = new ArrayList<>();
        WorkspaceController controller = new WorkspaceController(panel, service, startedSessions::add);
        controller.initialize();

        panel.selectProfile("vm-a");

        TestSupport.assertEquals(1, startedSessions.size(), "started session count");
        TestSupport.assertEquals("vm-a", startedSessions.get(0).profile().id(), "started profile id");
    }

    private static WorkspaceApplicationService serviceWithProfiles(List<WorkspaceProfile> profiles) {
        return new WorkspaceApplicationService(
                new InMemoryProfileRepository(profiles),
                profile -> new InMemoryRemoteSessionHandle());
    }

    private static final class InMemoryProfileRepository implements WorkspaceProfileRepository {
        private List<WorkspaceProfile> profiles;

        private InMemoryProfileRepository(List<WorkspaceProfile> profiles) {
            this.profiles = List.copyOf(profiles);
        }

        @Override
        public List<WorkspaceProfile> load() {
            return profiles;
        }

        @Override
        public void save(List<WorkspaceProfile> profiles) {
            this.profiles = List.copyOf(profiles);
        }
    }

    private static final class FailingStarter implements RemoteSessionStarter {
        @Override
        public RemoteSessionHandle start(WorkspaceProfile profile) {
            throw new IllegalStateException("connection refused");
        }
    }

    private static final class CapturingStarter implements RemoteSessionStarter {
        private InMemoryRemoteSessionHandle lastHandle;

        @Override
        public RemoteSessionHandle start(WorkspaceProfile profile) {
            lastHandle = new InMemoryRemoteSessionHandle();
            return lastHandle;
        }
    }
}
