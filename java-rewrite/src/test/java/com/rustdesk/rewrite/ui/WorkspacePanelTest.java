package com.rustdesk.rewrite.ui;

import com.rustdesk.rewrite.config.DirectAccessSettings;
import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessageType;
import com.rustdesk.rewrite.workspace.WorkspaceProfile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class WorkspacePanelTest {
    public static void main(String[] args) throws java.io.IOException {
        usesEnterpriseWorkspaceLayout();
        masksAccessTokenFields();
        rendersProfileList();
        rendersAndSubmitsWorkspaceProfile();
        invalidWorkspaceProfileShowsErrorWithoutSubmitting();
        submitsWorkspaceProfileDelete();
        submitsWorkspaceProfileDisconnect();
        selectingProfileRequestsOpen();
        rendersIncomingDirectSessionCount();
        submitsIncomingDirectSessionClose();
        rendersAndSubmitsDirectAccessSettings();
        invalidDirectAccessSettingsShowsErrorWithoutSubmitting();
        rendersDirectAccessRuntimeStatus();
        rendersRemoteScreenFrame();
        sendsRemoteInputEventsThroughConfiguredAction();
    }

    private static void masksAccessTokenFields() {
        WorkspacePanel panel = new WorkspacePanel();

        TestSupport.assertTrue(panel.isWorkspaceProfileAccessTokenMasked(), "profile access token masked");
        TestSupport.assertTrue(panel.isDirectAccessTokenMasked(), "direct access token masked");
    }

    private static void submitsIncomingDirectSessionClose() {
        WorkspacePanel panel = new WorkspacePanel();
        List<Integer> closedIndexes = new ArrayList<>();
        panel.setIncomingDirectSessionCloseAction(closedIndexes::add);
        panel.showIncomingDirectSessionCount(2);

        panel.closeLatestIncomingDirectSession();

        TestSupport.assertEquals(List.of(1), closedIndexes, "closed incoming session indexes");
    }

    private static void submitsWorkspaceProfileDisconnect() {
        WorkspacePanel panel = new WorkspacePanel();
        List<String> disconnected = new ArrayList<>();
        panel.setWorkspaceProfileDisconnectAction(disconnected::add);
        panel.showWorkspaceProfile(WorkspaceProfile.direct("vm-a", "VM A", "10.0.0.10"));

        panel.disconnectWorkspaceProfile();

        TestSupport.assertEquals(List.of("vm-a"), disconnected, "disconnected profile ids");
    }

    private static void submitsWorkspaceProfileDelete() {
        WorkspacePanel panel = new WorkspacePanel();
        List<String> deleted = new ArrayList<>();
        panel.setWorkspaceProfileDeleteAction(deleted::add);
        panel.showWorkspaceProfile(WorkspaceProfile.direct("vm-a", "VM A", "10.0.0.10"));

        panel.deleteWorkspaceProfile();

        TestSupport.assertEquals(List.of("vm-a"), deleted, "deleted profile ids");
    }

    private static void rendersAndSubmitsWorkspaceProfile() {
        WorkspacePanel panel = new WorkspacePanel();
        List<WorkspaceProfile> submitted = new ArrayList<>();
        panel.setWorkspaceProfileAction(submitted::add);

        panel.showWorkspaceProfile(WorkspaceProfile.direct("vm-a", "VM A", "10.0.0.10:22000", "secret-code"));

        TestSupport.assertEquals("vm-a", panel.workspaceProfileIdText(), "profile id");
        TestSupport.assertEquals("VM A", panel.workspaceProfileNameText(), "profile name");
        TestSupport.assertEquals("10.0.0.10:22000", panel.workspaceProfileTargetText(), "profile target");
        TestSupport.assertEquals("secret-code", panel.workspaceProfileAccessTokenText(), "profile access token");

        panel.submitWorkspaceProfile("vm-b", "VM B", "10.0.0.11", "new-code");

        TestSupport.assertEquals(1, submitted.size(), "submitted profile count");
        TestSupport.assertEquals("vm-b", submitted.get(0).id(), "submitted id");
        TestSupport.assertEquals("VM B", submitted.get(0).name(), "submitted name");
        TestSupport.assertEquals("10.0.0.11:21118", submitted.get(0).connectionTarget(), "submitted target");
        TestSupport.assertEquals("new-code", submitted.get(0).accessToken(), "submitted token");
    }

    private static void invalidWorkspaceProfileShowsErrorWithoutSubmitting() {
        WorkspacePanel panel = new WorkspacePanel();
        List<WorkspaceProfile> submitted = new ArrayList<>();
        panel.setWorkspaceProfileAction(submitted::add);

        panel.submitWorkspaceProfile("vm-a", "VM A", "10.0.0.10", "secret\nprofile-id=evil");

        TestSupport.assertTrue(submitted.isEmpty(), "invalid profile not submitted");
        TestSupport.assertEquals(
                "远程桌面配置无效: accessToken must not contain line breaks",
                panel.statusText(),
                "invalid profile status");
    }

    private static void usesEnterpriseWorkspaceLayout() {
        WorkspacePanel panel = new WorkspacePanel();

        TestSupport.assertEquals(0.90d, panel.remoteAreaWeight(), "remote area weight");
        TestSupport.assertEquals("选择右侧远程桌面开始连接", panel.statusText(), "empty status");
    }

    private static void rendersProfileList() {
        WorkspacePanel panel = new WorkspacePanel();

        panel.setProfiles(List.of(
                WorkspaceProfile.direct("vm-a", "VM A", "10.0.0.10"),
                WorkspaceProfile.direct("vm-b", "VM B", "10.0.0.11")));

        TestSupport.assertEquals(2, panel.profileCount(), "profile count");
        TestSupport.assertEquals("VM A", panel.profileNameAt(0), "first profile");
        TestSupport.assertEquals("VM B", panel.profileNameAt(1), "second profile");
    }

    private static void selectingProfileRequestsOpen() {
        WorkspacePanel panel = new WorkspacePanel();
        List<String> opened = new ArrayList<>();
        panel.setOpenProfileAction(opened::add);
        panel.setProfiles(List.of(
                WorkspaceProfile.direct("vm-a", "VM A", "10.0.0.10"),
                WorkspaceProfile.direct("vm-b", "VM B", "10.0.0.11")));

        panel.selectProfile("vm-b");

        TestSupport.assertEquals(List.of("vm-b"), opened, "opened ids");
        TestSupport.assertEquals("正在打开 VM B (10.0.0.11:21118)", panel.statusText(), "status");
    }

    private static void rendersIncomingDirectSessionCount() {
        WorkspacePanel panel = new WorkspacePanel();

        TestSupport.assertEquals("入站直连: 0", panel.incomingDirectSessionText(), "initial incoming direct count");

        panel.showIncomingDirectSessionCount(2);

        TestSupport.assertEquals("入站直连: 2", panel.incomingDirectSessionText(), "updated incoming direct count");
    }

    private static void rendersAndSubmitsDirectAccessSettings() {
        WorkspacePanel panel = new WorkspacePanel();
        List<DirectAccessSettings> submitted = new ArrayList<>();
        panel.setDirectAccessSettingsAction(submitted::add);

        panel.showDirectAccessSettings(new DirectAccessSettings(
                false,
                21118,
                "secret-code",
                List.of("office-host", "lab-host")));

        TestSupport.assertFalse(panel.isDirectAccessEnabled(), "direct access disabled");
        TestSupport.assertEquals("21118", panel.directAccessPortText(), "direct access port");
        TestSupport.assertEquals("secret-code", panel.directAccessTokenText(), "direct access token");
        TestSupport.assertEquals(
                "office-host,lab-host",
                panel.directAccessAllowedProfileIdsText(),
                "direct access allowed profile ids");

        panel.submitDirectAccessSettings(true, 22000, "new-code", "vm-a, vm-b");

        TestSupport.assertEquals(1, submitted.size(), "submitted setting count");
        TestSupport.assertTrue(submitted.get(0).enabled(), "submitted enabled");
        TestSupport.assertEquals(22000, submitted.get(0).port(), "submitted port");
        TestSupport.assertEquals("new-code", submitted.get(0).accessToken(), "submitted token");
        TestSupport.assertEquals(List.of("vm-a", "vm-b"), submitted.get(0).allowedProfileIds(), "submitted allowed profile ids");
    }

    private static void invalidDirectAccessSettingsShowsErrorWithoutSubmitting() {
        WorkspacePanel panel = new WorkspacePanel();
        List<DirectAccessSettings> submitted = new ArrayList<>();
        panel.setDirectAccessSettingsAction(submitted::add);

        panel.submitDirectAccessSettings(true, 22000, "secret\ndirect-access-token=evil");

        TestSupport.assertTrue(submitted.isEmpty(), "invalid direct access settings not submitted");
        TestSupport.assertEquals(
                "Direct IP 设置无效: accessToken must not contain line breaks",
                panel.statusText(),
                "invalid direct access status");
    }

    private static void rendersDirectAccessRuntimeStatus() {
        WorkspacePanel panel = new WorkspacePanel();

        TestSupport.assertEquals("Direct IP: 已关闭", panel.directAccessStatusText(), "initial direct access status");

        panel.showDirectAccessRuntime(true, 22000);

        TestSupport.assertEquals("Direct IP: 监听 :22000", panel.directAccessStatusText(), "running direct access status");

        panel.showDirectAccessRuntime(false, 0);

        TestSupport.assertEquals("Direct IP: 已关闭", panel.directAccessStatusText(), "stopped direct access status");
    }

    private static void rendersRemoteScreenFrame() throws java.io.IOException {
        WorkspacePanel panel = new WorkspacePanel();

        panel.showRemoteFrame(RemoteDesktopMessage.screenFrame(
                1,
                1,
                "raw-rgba",
                new byte[] {(byte) 0xff, 0, 0, (byte) 0xff}));

        TestSupport.assertEquals(1, panel.remoteScreenWidth(), "remote screen width");
        TestSupport.assertEquals(1, panel.remoteScreenHeight(), "remote screen height");
    }

    private static void sendsRemoteInputEventsThroughConfiguredAction() throws IOException {
        WorkspacePanel panel = new WorkspacePanel();
        List<String> events = new ArrayList<>();
        panel.setRemoteInputEventAction(events::add);

        panel.dispatchRemoteMouseMove(7, 8);
        panel.dispatchRemoteKeyDown(65);

        TestSupport.assertEquals(List.of("mouse.move x=7 y=8", "key.down code=65"), events, "remote input events");
    }
}
