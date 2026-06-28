package com.rustdesk.rewrite.workspace;

import com.rustdesk.rewrite.net.DirectAddress;
import com.rustdesk.rewrite.net.TestSupport;

import java.util.List;

public final class WorkspaceProfileTest {
    public static void main(String[] args) {
        profileNormalizesDirectEndpoint();
        profileCarriesOptionalAccessToken();
        profileRejectsLineBreaksInHandshakeFields();
        defaultEnterpriseTargetsMatchKnownWindowsVirtualMachines();
    }

    private static void profileNormalizesDirectEndpoint() {
        WorkspaceProfile profile = WorkspaceProfile.direct(
                "windows-vm-130",
                "Windows VM 130",
                "172.16.192.130");

        TestSupport.assertEquals("windows-vm-130", profile.id(), "id");
        TestSupport.assertEquals("Windows VM 130", profile.name(), "name");
        TestSupport.assertEquals(new DirectAddress("172.16.192.130", 21118), profile.address(), "address");
        TestSupport.assertEquals("172.16.192.130:21118", profile.connectionTarget(), "connection target");
        TestSupport.assertEquals("", profile.accessToken(), "default access token");
    }

    private static void profileCarriesOptionalAccessToken() {
        WorkspaceProfile profile = WorkspaceProfile.direct(
                "windows-vm-130",
                "Windows VM 130",
                "172.16.192.130",
                " secret-code ");

        TestSupport.assertEquals("secret-code", profile.accessToken(), "access token");
    }

    private static void profileRejectsLineBreaksInHandshakeFields() {
        TestSupport.assertThrows(
                IllegalArgumentException.class,
                () -> WorkspaceProfile.direct("desk-a\nprofile-name=evil", "Desk A", "127.0.0.1"),
                "profile id line break");
        TestSupport.assertThrows(
                IllegalArgumentException.class,
                () -> WorkspaceProfile.direct("desk-a", "Desk A\ntarget=evil", "127.0.0.1"),
                "profile name line break");
        TestSupport.assertThrows(
                IllegalArgumentException.class,
                () -> WorkspaceProfile.direct("desk-a", "Desk A", "127.0.0.1", "secret\naccess-token=evil"),
                "profile access token line break");
    }

    private static void defaultEnterpriseTargetsMatchKnownWindowsVirtualMachines() {
        List<WorkspaceProfile> profiles = DefaultWorkspaceProfiles.enterpriseWechatTargets();

        TestSupport.assertEquals(2, profiles.size(), "profile count");
        TestSupport.assertEquals("windows-vm-172-16-192-130", profiles.get(0).id(), "first id");
        TestSupport.assertEquals("172.16.192.130:21118", profiles.get(0).connectionTarget(), "first target");
        TestSupport.assertEquals("windows-vm-172-16-192-131", profiles.get(1).id(), "second id");
        TestSupport.assertEquals("172.16.192.131:21118", profiles.get(1).connectionTarget(), "second target");

        TestSupport.assertThrows(
                UnsupportedOperationException.class,
                () -> profiles.add(WorkspaceProfile.direct("extra", "Extra", "172.16.192.132")),
                "defaults are immutable");
    }
}
