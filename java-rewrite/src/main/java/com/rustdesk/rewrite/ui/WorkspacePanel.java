package com.rustdesk.rewrite.ui;

import com.rustdesk.rewrite.config.DirectAccessSettings;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;
import com.rustdesk.rewrite.workspace.WorkspaceProfile;
import com.rustdesk.rewrite.session.ActiveRemoteSession;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

public final class WorkspacePanel extends JPanel {
    private static final double REMOTE_AREA_WEIGHT = 0.90d;
    private static final String EMPTY_STATUS = "选择右侧远程桌面开始连接";
    private static final String INCOMING_DIRECT_PREFIX = "入站直连: ";
    private static final String DIRECT_ACCESS_STOPPED = "Direct IP: 已关闭";

    private final JLabel statusLabel = new JLabel(EMPTY_STATUS, JLabel.CENTER);
    private final RemoteScreenView remoteScreenView = new RemoteScreenView();
    private final JLabel incomingDirectSessionLabel = new JLabel(INCOMING_DIRECT_PREFIX + "0");
    private final JLabel directAccessStatusLabel = new JLabel(DIRECT_ACCESS_STOPPED);
    private final JTextField workspaceProfileIdField = new JTextField("", 8);
    private final JTextField workspaceProfileNameField = new JTextField("", 8);
    private final JTextField workspaceProfileTargetField = new JTextField("", 10);
    private final JPasswordField workspaceProfileAccessTokenField = new JPasswordField("", 8);
    private final JCheckBox directAccessEnabledBox = new JCheckBox("Direct IP Access");
    private final JTextField directAccessPortField = new JTextField(Integer.toString(DirectAccessSettings.DEFAULT_PORT), 6);
    private final JPasswordField directAccessTokenField = new JPasswordField("", 8);
    private final JTextField directAccessAllowedProfileIdsField = new JTextField("", 10);
    private final DefaultListModel<WorkspaceProfile> profileListModel = new DefaultListModel<>();
    private final JList<WorkspaceProfile> profileList = new JList<>(profileListModel);
    private final JSplitPane splitPane;
    private int incomingDirectSessionCount;
    private Consumer<String> openProfileAction = id -> {
    };
    private Consumer<WorkspaceProfile> workspaceProfileAction = profile -> {
    };
    private Consumer<String> workspaceProfileDeleteAction = id -> {
    };
    private Consumer<String> workspaceProfileDisconnectAction = id -> {
    };
    private Consumer<Integer> incomingDirectSessionCloseAction = index -> {
    };
    private Consumer<DirectAccessSettings> directAccessSettingsAction = settings -> {
    };
    private Consumer<Path> remoteFileSendAction = file -> {
    };

    public WorkspacePanel() {
        super(new BorderLayout());

        JPanel remoteArea = new JPanel(new BorderLayout());
        remoteArea.setBackground(new Color(22, 24, 28));
        remoteArea.setMinimumSize(new Dimension(900, 600));
        statusLabel.setForeground(new Color(220, 224, 230));
        remoteArea.add(remoteScreenView, BorderLayout.CENTER);
        remoteArea.add(statusLabel, BorderLayout.SOUTH);

        JPanel navigationArea = new JPanel(new BorderLayout(0, 8));
        navigationArea.setBorder(BorderFactory.createEmptyBorder(12, 8, 12, 8));
        navigationArea.setMinimumSize(new Dimension(120, 600));
        navigationArea.add(new JLabel("远程桌面"), BorderLayout.NORTH);

        profileList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        profileList.setCellRenderer(new ProfileCellRenderer());
        profileList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                WorkspaceProfile profile = profileList.getSelectedValue();
                if (profile != null) {
                    showWorkspaceProfile(profile);
                    statusLabel.setText("正在打开 " + profile.name() + " (" + profile.connectionTarget() + ")");
                    openProfileAction.accept(profile.id());
                }
            }
        });
        navigationArea.add(new JScrollPane(profileList), BorderLayout.CENTER);
        navigationArea.add(settingsPanel(), BorderLayout.SOUTH);

        splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, remoteArea, navigationArea);
        splitPane.setResizeWeight(REMOTE_AREA_WEIGHT);
        splitPane.setContinuousLayout(true);
        splitPane.setDividerSize(6);
        splitPane.setBorder(BorderFactory.createEmptyBorder());
        add(splitPane, BorderLayout.CENTER);
    }

    public void setProfiles(List<WorkspaceProfile> profiles) {
        profileListModel.clear();
        for (WorkspaceProfile profile : profiles) {
            profileListModel.addElement(profile);
        }
    }

    public void setOpenProfileAction(Consumer<String> openProfileAction) {
        if (openProfileAction == null) {
            throw new IllegalArgumentException("openProfileAction is required");
        }
        this.openProfileAction = openProfileAction;
    }

    public void setDirectAccessSettingsAction(Consumer<DirectAccessSettings> directAccessSettingsAction) {
        if (directAccessSettingsAction == null) {
            throw new IllegalArgumentException("directAccessSettingsAction is required");
        }
        this.directAccessSettingsAction = directAccessSettingsAction;
    }

    public void setWorkspaceProfileAction(Consumer<WorkspaceProfile> workspaceProfileAction) {
        if (workspaceProfileAction == null) {
            throw new IllegalArgumentException("workspaceProfileAction is required");
        }
        this.workspaceProfileAction = workspaceProfileAction;
    }

    public void setWorkspaceProfileDeleteAction(Consumer<String> workspaceProfileDeleteAction) {
        if (workspaceProfileDeleteAction == null) {
            throw new IllegalArgumentException("workspaceProfileDeleteAction is required");
        }
        this.workspaceProfileDeleteAction = workspaceProfileDeleteAction;
    }

    public void setWorkspaceProfileDisconnectAction(Consumer<String> workspaceProfileDisconnectAction) {
        if (workspaceProfileDisconnectAction == null) {
            throw new IllegalArgumentException("workspaceProfileDisconnectAction is required");
        }
        this.workspaceProfileDisconnectAction = workspaceProfileDisconnectAction;
    }

    public void setIncomingDirectSessionCloseAction(Consumer<Integer> incomingDirectSessionCloseAction) {
        if (incomingDirectSessionCloseAction == null) {
            throw new IllegalArgumentException("incomingDirectSessionCloseAction is required");
        }
        this.incomingDirectSessionCloseAction = incomingDirectSessionCloseAction;
    }

    public void setRemoteInputEventAction(Consumer<String> remoteInputEventAction) {
        remoteScreenView.setInputEventAction(remoteInputEventAction);
    }

    public void setRemoteFileSendAction(Consumer<Path> remoteFileSendAction) {
        if (remoteFileSendAction == null) {
            throw new IllegalArgumentException("remoteFileSendAction is required");
        }
        this.remoteFileSendAction = remoteFileSendAction;
    }

    public void showConnected(ActiveRemoteSession session) {
        statusLabel.setText("已连接 " + session.profile().name() + " (" + session.connectionTarget() + ")");
    }

    public void showProfileSaved(WorkspaceProfile profile) {
        if (profile == null) {
            throw new IllegalArgumentException("profile is required");
        }
        statusLabel.setText("已保存 " + profile.name() + " (" + profile.connectionTarget() + ")");
    }

    public void showProfileDeleted(String profileId) {
        statusLabel.setText("已删除 " + profileId);
    }

    public void showProfileDisconnected(String profileId) {
        statusLabel.setText("已断开 " + profileId);
    }

    public void showNoActiveProfileSession(String profileId) {
        statusLabel.setText("没有活动会话 " + profileId);
    }

    public void showIncomingDirectSessionClosed(String profileId) {
        statusLabel.setText("已关闭入站直连 " + profileId);
    }

    public void showError(String message) {
        statusLabel.setText(message);
    }

    public void showRemoteFrame(RemoteDesktopMessage message) throws IOException {
        remoteScreenView.showFrame(message);
        statusLabel.setText("远程屏幕 " + message.width() + "x" + message.height());
    }

    public void dispatchRemoteMouseMove(int x, int y) {
        remoteScreenView.dispatchMouseMove(x, y);
    }

    public void dispatchRemoteKeyDown(int keyCode) {
        remoteScreenView.dispatchKeyDown(keyCode);
    }

    public void sendRemoteFile(Path file) {
        if (file == null) {
            throw new IllegalArgumentException("file is required");
        }
        remoteFileSendAction.accept(file);
    }

    public void showDirectAccessSettings(DirectAccessSettings settings) {
        if (settings == null) {
            throw new IllegalArgumentException("settings is required");
        }
        directAccessEnabledBox.setSelected(settings.enabled());
        directAccessPortField.setText(Integer.toString(settings.port()));
        directAccessTokenField.setText(settings.accessToken());
        directAccessAllowedProfileIdsField.setText(String.join(",", settings.allowedProfileIds()));
    }

    public void showDirectAccessRuntime(boolean running, int port) {
        if (running) {
            directAccessStatusLabel.setText("Direct IP: 监听 :" + port);
        } else {
            directAccessStatusLabel.setText(DIRECT_ACCESS_STOPPED);
        }
    }

    public void showIncomingDirectSessionCount(int count) {
        if (count < 0) {
            throw new IllegalArgumentException("count must not be negative");
        }
        incomingDirectSessionCount = count;
        incomingDirectSessionLabel.setText(INCOMING_DIRECT_PREFIX + count);
    }

    public void showWorkspaceProfile(WorkspaceProfile profile) {
        if (profile == null) {
            throw new IllegalArgumentException("profile is required");
        }
        workspaceProfileIdField.setText(profile.id());
        workspaceProfileNameField.setText(profile.name());
        workspaceProfileTargetField.setText(profile.connectionTarget());
        workspaceProfileAccessTokenField.setText(profile.accessToken());
    }

    public void submitWorkspaceProfile(String id, String name, String target, String accessToken) {
        try {
            WorkspaceProfile profile = WorkspaceProfile.direct(id, name, target, accessToken);
            showWorkspaceProfile(profile);
            workspaceProfileAction.accept(profile);
        } catch (IllegalArgumentException error) {
            showError("远程桌面配置无效: " + error.getMessage());
        }
    }

    public void deleteWorkspaceProfile() {
        String profileId = workspaceProfileIdField.getText().trim();
        if (profileId.isBlank()) {
            showError("远程桌面配置无效: profileId is required");
            return;
        }
        workspaceProfileDeleteAction.accept(profileId);
    }

    public void disconnectWorkspaceProfile() {
        String profileId = workspaceProfileIdField.getText().trim();
        if (profileId.isBlank()) {
            showError("远程桌面配置无效: profileId is required");
            return;
        }
        workspaceProfileDisconnectAction.accept(profileId);
    }

    public void closeLatestIncomingDirectSession() {
        if (incomingDirectSessionCount <= 0) {
            showError("没有入站直连会话");
            return;
        }
        incomingDirectSessionCloseAction.accept(incomingDirectSessionCount - 1);
    }

    public void submitDirectAccessSettings(boolean enabled, int port) {
        submitDirectAccessSettings(enabled, port, passwordText(directAccessTokenField));
    }

    public void submitDirectAccessSettings(boolean enabled, int port, String accessToken) {
        submitDirectAccessSettings(enabled, port, accessToken, "");
    }

    public void submitDirectAccessSettings(boolean enabled, int port, String accessToken, String allowedProfileIds) {
        try {
            DirectAccessSettings settings = new DirectAccessSettings(
                    enabled,
                    port,
                    accessToken,
                    parseAllowedProfileIds(allowedProfileIds));
            showDirectAccessSettings(settings);
            directAccessSettingsAction.accept(settings);
        } catch (IllegalArgumentException error) {
            showError("Direct IP 设置无效: " + error.getMessage());
        }
    }

    public void selectProfile(String profileId) {
        for (int index = 0; index < profileListModel.size(); index++) {
            if (profileListModel.get(index).id().equals(profileId)) {
                profileList.setSelectedIndex(index);
                return;
            }
        }
        throw new IllegalArgumentException("unknown workspace profile: " + profileId);
    }

    public double remoteAreaWeight() {
        return splitPane.getResizeWeight();
    }

    public String statusText() {
        return statusLabel.getText();
    }

    public String incomingDirectSessionText() {
        return incomingDirectSessionLabel.getText();
    }

    public String directAccessStatusText() {
        return directAccessStatusLabel.getText();
    }

    public boolean isDirectAccessEnabled() {
        return directAccessEnabledBox.isSelected();
    }

    public String directAccessPortText() {
        return directAccessPortField.getText();
    }

    public String directAccessTokenText() {
        return passwordText(directAccessTokenField);
    }

    public String directAccessAllowedProfileIdsText() {
        return directAccessAllowedProfileIdsField.getText();
    }

    public boolean isDirectAccessTokenMasked() {
        return directAccessTokenField instanceof JPasswordField;
    }

    public String workspaceProfileIdText() {
        return workspaceProfileIdField.getText();
    }

    public String workspaceProfileNameText() {
        return workspaceProfileNameField.getText();
    }

    public String workspaceProfileTargetText() {
        return workspaceProfileTargetField.getText();
    }

    public String workspaceProfileAccessTokenText() {
        return passwordText(workspaceProfileAccessTokenField);
    }

    public boolean isWorkspaceProfileAccessTokenMasked() {
        return workspaceProfileAccessTokenField instanceof JPasswordField;
    }

    public int remoteScreenWidth() {
        return remoteScreenView.latestImage() == null ? 0 : remoteScreenView.latestImage().getWidth();
    }

    public int remoteScreenHeight() {
        return remoteScreenView.latestImage() == null ? 0 : remoteScreenView.latestImage().getHeight();
    }

    public int profileCount() {
        return profileListModel.size();
    }

    public String profileNameAt(int index) {
        return profileListModel.get(index).name();
    }

    private JPanel settingsPanel() {
        JPanel panel = new JPanel(new GridLayout(0, 1, 0, 6));
        panel.add(workspaceProfilePanel());
        panel.add(directAccessSettingsPanel());
        return panel;
    }

    private JPanel workspaceProfilePanel() {
        JPanel panel = new JPanel(new GridLayout(0, 1, 0, 6));
        JButton saveButton = new JButton("保存远程桌面");
        JButton deleteButton = new JButton("删除远程桌面");
        JButton disconnectButton = new JButton("断开远程桌面");
        saveButton.addActionListener(event -> applyWorkspaceProfileFromFields());
        deleteButton.addActionListener(event -> deleteWorkspaceProfile());
        disconnectButton.addActionListener(event -> disconnectWorkspaceProfile());
        panel.add(new JLabel("远程桌面配置"));
        panel.add(workspaceProfileIdField);
        panel.add(workspaceProfileNameField);
        panel.add(workspaceProfileTargetField);
        panel.add(workspaceProfileAccessTokenField);
        panel.add(saveButton);
        panel.add(disconnectButton);
        panel.add(deleteButton);
        return panel;
    }

    private JPanel directAccessSettingsPanel() {
        JPanel panel = new JPanel(new GridLayout(0, 1, 0, 6));
        JButton applyButton = new JButton("应用 Direct IP");
        JButton closeIncomingButton = new JButton("关闭入站直连");
        applyButton.addActionListener(event -> applyDirectAccessSettingsFromFields());
        closeIncomingButton.addActionListener(event -> closeLatestIncomingDirectSession());
        panel.add(directAccessEnabledBox);
        panel.add(directAccessPortField);
        panel.add(directAccessTokenField);
        panel.add(directAccessAllowedProfileIdsField);
        panel.add(applyButton);
        panel.add(closeIncomingButton);
        panel.add(directAccessStatusLabel);
        panel.add(incomingDirectSessionLabel);
        return panel;
    }

    private void applyWorkspaceProfileFromFields() {
        submitWorkspaceProfile(
                workspaceProfileIdField.getText(),
                workspaceProfileNameField.getText(),
                workspaceProfileTargetField.getText(),
                passwordText(workspaceProfileAccessTokenField));
    }

    private void applyDirectAccessSettingsFromFields() {
        int port;
        try {
            port = Integer.parseInt(directAccessPortField.getText().trim());
        } catch (NumberFormatException error) {
            port = DirectAccessSettings.DEFAULT_PORT;
        }
        submitDirectAccessSettings(
                directAccessEnabledBox.isSelected(),
                port,
                passwordText(directAccessTokenField),
                directAccessAllowedProfileIdsField.getText());
    }

    private static String passwordText(JPasswordField field) {
        return new String(field.getPassword());
    }

    private static List<String> parseAllowedProfileIds(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(profileId -> !profileId.isBlank())
                .toList();
    }

    private static final class ProfileCellRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(
                JList<?> list,
                Object value,
                int index,
                boolean isSelected,
                boolean cellHasFocus) {
            JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            if (value instanceof WorkspaceProfile profile) {
                label.setText(profile.name() + " - " + profile.connectionTarget());
                label.setToolTipText(profile.name() + " - " + profile.connectionTarget());
            }
            label.setBorder(BorderFactory.createEmptyBorder(8, 6, 8, 6));
            return label;
        }
    }
}
