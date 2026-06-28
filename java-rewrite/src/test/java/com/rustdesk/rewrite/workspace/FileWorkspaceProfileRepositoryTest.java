package com.rustdesk.rewrite.workspace;

import com.rustdesk.rewrite.net.TestSupport;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.List;
import java.util.Set;

public final class FileWorkspaceProfileRepositoryTest {
    public static void main(String[] args) throws IOException {
        missingStoreReturnsDefaultProfiles();
        savedProfilesLoadInOriginalOrder();
        savedIpv6ProfilesRoundTripWithBracketedEndpoint();
        savedProfilesPersistAccessTokens();
        savedProfilesDoNotContainPasswordFields();
        saveReplacesReadOnlyExistingStoreWhenDirectoryIsWritable();
        storedProfilesWithDuplicateIdsAreRejected();
        duplicateSavedProfileIdsAreRejected();
    }

    private static void missingStoreReturnsDefaultProfiles() throws IOException {
        Path store = tempStore();
        FileWorkspaceProfileRepository repository = new FileWorkspaceProfileRepository(
                store,
                DefaultWorkspaceProfiles.enterpriseWechatTargets());

        List<WorkspaceProfile> profiles = repository.load();

        TestSupport.assertEquals(2, profiles.size(), "default count");
        TestSupport.assertEquals("172.16.192.130:21118", profiles.get(0).connectionTarget(), "first default");
        TestSupport.assertEquals("172.16.192.131:21118", profiles.get(1).connectionTarget(), "second default");
    }

    private static void savedProfilesLoadInOriginalOrder() throws IOException {
        Path store = tempStore();
        FileWorkspaceProfileRepository repository = new FileWorkspaceProfileRepository(
                store,
                DefaultWorkspaceProfiles.enterpriseWechatTargets());

        repository.save(List.of(
                WorkspaceProfile.direct("vm-a", "VM A", "10.0.0.10:22000"),
                WorkspaceProfile.direct("vm-b", "VM B", "10.0.0.11")));

        List<WorkspaceProfile> profiles = repository.load();

        TestSupport.assertEquals(2, profiles.size(), "saved count");
        TestSupport.assertEquals("vm-a", profiles.get(0).id(), "first id");
        TestSupport.assertEquals("10.0.0.10:22000", profiles.get(0).connectionTarget(), "first target");
        TestSupport.assertEquals("vm-b", profiles.get(1).id(), "second id");
        TestSupport.assertEquals("10.0.0.11:21118", profiles.get(1).connectionTarget(), "second target");
        TestSupport.assertEquals("", profiles.get(1).accessToken(), "second access token");
    }

    private static void savedIpv6ProfilesRoundTripWithBracketedEndpoint() throws IOException {
        Path store = tempStore();
        FileWorkspaceProfileRepository repository = new FileWorkspaceProfileRepository(
                store,
                DefaultWorkspaceProfiles.enterpriseWechatTargets());

        repository.save(List.of(WorkspaceProfile.direct("vm-v6", "VM IPv6", "[2001:db8::1]:22000")));

        String content = Files.readString(store);
        List<WorkspaceProfile> profiles = repository.load();

        TestSupport.assertTrue(content.contains("profiles.0.target=[2001\\:db8\\:\\:1]\\:22000"), "stored IPv6 target");
        TestSupport.assertEquals("2001:db8::1", profiles.get(0).address().host(), "loaded IPv6 host");
        TestSupport.assertEquals(22000, profiles.get(0).address().port(), "loaded IPv6 port");
        TestSupport.assertEquals("[2001:db8::1]:22000", profiles.get(0).connectionTarget(), "loaded IPv6 target");
    }

    private static void savedProfilesPersistAccessTokens() throws IOException {
        Path store = tempStore();
        FileWorkspaceProfileRepository repository = new FileWorkspaceProfileRepository(
                store,
                DefaultWorkspaceProfiles.enterpriseWechatTargets());

        repository.save(List.of(WorkspaceProfile.direct("vm-a", "VM A", "10.0.0.10", "secret-code")));

        String content = Files.readString(store);
        List<WorkspaceProfile> profiles = repository.load();

        TestSupport.assertTrue(content.contains("profiles.0.access-token=secret-code"), "access token key");
        TestSupport.assertEquals("secret-code", profiles.get(0).accessToken(), "loaded access token");
    }

    private static void savedProfilesDoNotContainPasswordFields() throws IOException {
        Path store = tempStore();
        FileWorkspaceProfileRepository repository = new FileWorkspaceProfileRepository(
                store,
                DefaultWorkspaceProfiles.enterpriseWechatTargets());

        repository.save(List.of(WorkspaceProfile.direct("vm-a", "VM A", "10.0.0.10")));

        String content = Files.readString(store);
        TestSupport.assertFalse(content.contains("password"), "password is not persisted");
        TestSupport.assertFalse(content.contains("credential"), "credential is not persisted");
    }

    private static void saveReplacesReadOnlyExistingStoreWhenDirectoryIsWritable() throws IOException {
        Path store = tempStore();
        FileWorkspaceProfileRepository repository = new FileWorkspaceProfileRepository(
                store,
                DefaultWorkspaceProfiles.enterpriseWechatTargets());
        repository.save(List.of(WorkspaceProfile.direct("old", "Old", "10.0.0.1")));
        Files.setPosixFilePermissions(store, Set.of(PosixFilePermission.OWNER_READ));

        repository.save(List.of(WorkspaceProfile.direct("new", "New", "10.0.0.2")));

        List<WorkspaceProfile> profiles = repository.load();
        TestSupport.assertEquals(1, profiles.size(), "profile count after replace");
        TestSupport.assertEquals("new", profiles.get(0).id(), "replaced profile id");
        TestSupport.assertFalse(Files.exists(store.resolveSibling(store.getFileName() + ".tmp")), "temporary profile store removed");
    }

    private static void storedProfilesWithDuplicateIdsAreRejected() throws IOException {
        Path store = tempStore();
        Files.createDirectories(store.getParent());
        Files.writeString(store, ""
                + "profiles.count=2\n"
                + "profiles.0.id=vm-a\n"
                + "profiles.0.name=VM A\n"
                + "profiles.0.target=10.0.0.10\n"
                + "profiles.1.id=vm-a\n"
                + "profiles.1.name=VM A Duplicate\n"
                + "profiles.1.target=10.0.0.11\n");
        FileWorkspaceProfileRepository repository = new FileWorkspaceProfileRepository(
                store,
                DefaultWorkspaceProfiles.enterpriseWechatTargets());

        TestSupport.assertThrows(
                IllegalArgumentException.class,
                repository::load,
                "duplicate stored profile id");
    }

    private static void duplicateSavedProfileIdsAreRejected() throws IOException {
        FileWorkspaceProfileRepository repository = new FileWorkspaceProfileRepository(
                tempStore(),
                DefaultWorkspaceProfiles.enterpriseWechatTargets());

        TestSupport.assertThrows(
                IllegalArgumentException.class,
                () -> repository.save(List.of(
                        WorkspaceProfile.direct("vm-a", "VM A", "10.0.0.10"),
                        WorkspaceProfile.direct("vm-a", "VM A Duplicate", "10.0.0.11"))),
                "duplicate saved profile id");
    }

    private static Path tempStore() throws IOException {
        Path dir = Files.createTempDirectory("rustdesk-java-profiles");
        return dir.resolve("profiles.properties");
    }
}
