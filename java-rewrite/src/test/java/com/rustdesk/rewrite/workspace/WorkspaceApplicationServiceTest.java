package com.rustdesk.rewrite.workspace;

import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.session.ActiveRemoteSession;
import com.rustdesk.rewrite.session.InMemoryRemoteSessionHandle;
import com.rustdesk.rewrite.session.RemoteSessionHandle;
import com.rustdesk.rewrite.session.RemoteSessionStarter;

import java.io.IOException;
import java.util.List;

public final class WorkspaceApplicationServiceTest {
    public static void main(String[] args) throws IOException {
        loadsProfilesFromRepository();
        opensSessionByProfileId();
        savesNewProfileAndUpdatesExistingProfile();
        updatingProfileClosesOnlyThatProfileSession();
        deletesProfileById();
        deletingProfileClosesActiveSession();
        rejectsUnknownProfileId();
        repeatedOpenByProfileIdReusesActiveSession();
        closesActiveSessionByProfileId();
        closesActiveSessions();
        loadProfilesRejectsDuplicateProfileIds();
    }

    private static void deletingProfileClosesActiveSession() throws IOException {
        WorkspaceApplicationService service = new WorkspaceApplicationService(
                new InMemoryProfileRepository(List.of(
                        WorkspaceProfile.direct("vm-a", "VM A", "10.0.0.10"),
                        WorkspaceProfile.direct("vm-b", "VM B", "10.0.0.11"))),
                profile -> new InMemoryRemoteSessionHandle());
        ActiveRemoteSession session = service.open("vm-a");

        service.deleteProfile("vm-a");

        TestSupport.assertFalse(session.isAlive(), "deleted profile session closed");
    }

    private static void deletesProfileById() throws IOException {
        InMemoryProfileRepository repository = new InMemoryProfileRepository(List.of(
                WorkspaceProfile.direct("vm-a", "VM A", "10.0.0.10"),
                WorkspaceProfile.direct("vm-b", "VM B", "10.0.0.11")));
        WorkspaceApplicationService service = new WorkspaceApplicationService(
                repository,
                profile -> new InMemoryRemoteSessionHandle());

        List<WorkspaceProfile> profiles = service.deleteProfile("vm-a");

        TestSupport.assertEquals(1, profiles.size(), "profile count");
        TestSupport.assertEquals("vm-b", profiles.get(0).id(), "remaining profile");
        TestSupport.assertThrows(
                IllegalArgumentException.class,
                () -> service.deleteProfile("missing"),
                "unknown delete profile");
    }

    private static void closesActiveSessionByProfileId() throws IOException {
        WorkspaceApplicationService service = new WorkspaceApplicationService(
                new InMemoryProfileRepository(List.of(
                        WorkspaceProfile.direct("vm-a", "VM A", "10.0.0.10"),
                        WorkspaceProfile.direct("vm-b", "VM B", "10.0.0.11"))),
                profile -> new InMemoryRemoteSessionHandle());
        ActiveRemoteSession first = service.open("vm-a");
        ActiveRemoteSession second = service.open("vm-b");

        boolean closed = service.closeSession("vm-a");

        TestSupport.assertTrue(closed, "session closed");
        TestSupport.assertFalse(first.isAlive(), "closed session alive");
        TestSupport.assertTrue(second.isAlive(), "other session alive");
        TestSupport.assertFalse(service.closeSession("missing"), "missing session close");
    }

    private static void savesNewProfileAndUpdatesExistingProfile() throws IOException {
        InMemoryProfileRepository repository = new InMemoryProfileRepository(List.of(
                WorkspaceProfile.direct("vm-a", "VM A", "10.0.0.10")));
        WorkspaceApplicationService service = new WorkspaceApplicationService(
                repository,
                profile -> new InMemoryRemoteSessionHandle());

        service.saveProfile(WorkspaceProfile.direct("vm-b", "VM B", "10.0.0.11", "secret-code"));
        service.saveProfile(WorkspaceProfile.direct("vm-a", "VM A Updated", "10.0.0.12"));

        List<WorkspaceProfile> profiles = service.loadProfiles();
        TestSupport.assertEquals(2, profiles.size(), "profile count");
        TestSupport.assertEquals("vm-a", profiles.get(0).id(), "updated profile keeps position");
        TestSupport.assertEquals("VM A Updated", profiles.get(0).name(), "updated profile name");
        TestSupport.assertEquals("10.0.0.12:21118", profiles.get(0).connectionTarget(), "updated profile target");
        TestSupport.assertEquals("vm-b", profiles.get(1).id(), "new profile appended");
        TestSupport.assertEquals("secret-code", profiles.get(1).accessToken(), "new profile access token");
    }

    private static void updatingProfileClosesOnlyThatProfileSession() throws IOException {
        RecordingStarter starter = new RecordingStarter();
        WorkspaceApplicationService service = new WorkspaceApplicationService(
                new InMemoryProfileRepository(List.of(
                        WorkspaceProfile.direct("vm-a", "VM A", "10.0.0.10"),
                        WorkspaceProfile.direct("vm-b", "VM B", "10.0.0.11"))),
                starter);
        ActiveRemoteSession first = service.open("vm-a");
        ActiveRemoteSession other = service.open("vm-b");

        service.saveProfile(WorkspaceProfile.direct("vm-a", "VM A Updated", "10.0.0.12", "new-code"));
        ActiveRemoteSession updated = service.open("vm-a");

        TestSupport.assertFalse(first.isAlive(), "old updated profile session closed");
        TestSupport.assertTrue(other.isAlive(), "other profile session remains alive");
        TestSupport.assertNotSame(first, updated, "updated profile opens new session");
        TestSupport.assertEquals("10.0.0.12:21118", updated.connectionTarget(), "updated session target");
        TestSupport.assertEquals(3, starter.startCount(), "new session started after profile update");
    }

    private static void loadsProfilesFromRepository() throws IOException {
        WorkspaceApplicationService service = new WorkspaceApplicationService(
                new InMemoryProfileRepository(List.of(
                        WorkspaceProfile.direct("vm-a", "VM A", "10.0.0.10"),
                        WorkspaceProfile.direct("vm-b", "VM B", "10.0.0.11"))),
                profile -> new InMemoryRemoteSessionHandle());

        List<WorkspaceProfile> profiles = service.loadProfiles();

        TestSupport.assertEquals(2, profiles.size(), "profile count");
        TestSupport.assertEquals("vm-a", profiles.get(0).id(), "first id");
        TestSupport.assertEquals("vm-b", profiles.get(1).id(), "second id");
    }

    private static void opensSessionByProfileId() throws IOException {
        RecordingStarter starter = new RecordingStarter();
        WorkspaceApplicationService service = new WorkspaceApplicationService(
                new InMemoryProfileRepository(List.of(WorkspaceProfile.direct("vm-a", "VM A", "10.0.0.10"))),
                starter);

        ActiveRemoteSession session = service.open("vm-a");

        TestSupport.assertEquals("vm-a", session.profile().id(), "opened profile");
        TestSupport.assertEquals("10.0.0.10:21118", session.connectionTarget(), "connection target");
        TestSupport.assertEquals(1, starter.startCount(), "start count");
    }

    private static void rejectsUnknownProfileId() {
        WorkspaceApplicationService service = new WorkspaceApplicationService(
                new InMemoryProfileRepository(List.of(WorkspaceProfile.direct("vm-a", "VM A", "10.0.0.10"))),
                profile -> new InMemoryRemoteSessionHandle());

        TestSupport.assertThrows(
                IllegalArgumentException.class,
                () -> service.open("missing"),
                "unknown profile");
    }

    private static void repeatedOpenByProfileIdReusesActiveSession() throws IOException {
        RecordingStarter starter = new RecordingStarter();
        WorkspaceApplicationService service = new WorkspaceApplicationService(
                new InMemoryProfileRepository(List.of(WorkspaceProfile.direct("vm-a", "VM A", "10.0.0.10"))),
                starter);

        ActiveRemoteSession first = service.open("vm-a");
        ActiveRemoteSession second = service.open("vm-a");

        TestSupport.assertSame(first, second, "same session");
        TestSupport.assertEquals(1, starter.startCount(), "start count");
    }

    private static void closesActiveSessions() throws IOException {
        WorkspaceApplicationService service = new WorkspaceApplicationService(
                new InMemoryProfileRepository(List.of(WorkspaceProfile.direct("vm-a", "VM A", "10.0.0.10"))),
                profile -> new InMemoryRemoteSessionHandle());

        ActiveRemoteSession session = service.open("vm-a");

        service.close();

        TestSupport.assertFalse(session.isAlive(), "active session closed");
    }

    private static void loadProfilesRejectsDuplicateProfileIds() {
        WorkspaceApplicationService service = new WorkspaceApplicationService(
                new InMemoryProfileRepository(List.of(
                        WorkspaceProfile.direct("vm-a", "VM A", "10.0.0.10"),
                        WorkspaceProfile.direct("vm-a", "VM A Duplicate", "10.0.0.11"))),
                profile -> new InMemoryRemoteSessionHandle());

        TestSupport.assertThrows(
                IllegalArgumentException.class,
                service::loadProfiles,
                "duplicate profile id");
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

    private static final class RecordingStarter implements RemoteSessionStarter {
        private int startCount;

        @Override
        public RemoteSessionHandle start(WorkspaceProfile profile) {
            startCount++;
            return new InMemoryRemoteSessionHandle();
        }

        int startCount() {
            return startCount;
        }
    }
}
