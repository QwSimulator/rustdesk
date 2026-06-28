package com.rustdesk.rewrite.app;

import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.platform.LinuxSystemdUserService;
import com.rustdesk.rewrite.platform.MacLaunchAgentAutostart;

import java.awt.event.WindowAdapter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class RustDeskJavaRewriteAppTest {
    public static void main(String[] args) throws Exception {
        defaultLaunchOptionsUseRustDeskJavaStore();
        parsesExplicitStorePaths();
        parsesExplicitFileDownloadDirectory();
        parsesHelp();
        parsesConfigureDirectAccess();
        parsesSaveProfile();
        parsesListProfiles();
        parsesDeleteProfile();
        parsesInstallMacosAutostart();
        parsesUninstallMacosAutostart();
        parsesInstallLinuxUserService();
        parsesUninstallLinuxUserService();
        parsesHostService();
        parsesHostPermissionCheck();
        parsesHostPermissionGuide();
        parsesUiStartupSmokeTest();
        parsesDeploymentReadinessCheck();
        parsesWriteLanVerificationTemplate();
        parsesVerifyLanVerificationRecord();
        parsesProjectCompletionAudit();
        parsesDirectSelfTest();
        parsesDirectWorkflowSelfTest();
        parsesDirectWorkflowHost();
        parsesDirectWorkflowClient();
        parsesDirectRunnerWorkflowSelfTest();
        parsesDirectConnectionTest();
        installsMacosAutostartFromLaunchOptions();
        uninstallsMacosAutostartFromLaunchOptions();
        ignoresUnrelatedMacosAutostartAction();
        installsLinuxUserServiceFromLaunchOptions();
        uninstallsLinuxUserServiceFromLaunchOptions();
        runsHelpFromLaunchOptions();
        configuresDirectAccessFromLaunchOptions();
        savesProfileFromLaunchOptions();
        listsProfilesFromLaunchOptions();
        deletesProfileFromLaunchOptions();
        runsHostServiceFromLaunchOptions();
        runsHostPermissionCheckFromLaunchOptions();
        runsHostPermissionGuideFromLaunchOptions();
        runsUiStartupSmokeTestFromLaunchOptions();
        runsDeploymentReadinessCheckFromLaunchOptions();
        writesLanVerificationTemplateFromLaunchOptions();
        verifiesLanVerificationRecordFromLaunchOptions();
        runsProjectCompletionAuditFromLaunchOptions();
        runsDirectSelfTestFromLaunchOptions();
        runsDirectWorkflowSelfTestFromLaunchOptions();
        runsDirectWorkflowHostFromLaunchOptions();
        runsDirectWorkflowClientFromLaunchOptions();
        runsDirectRunnerWorkflowSelfTestFromLaunchOptions();
        runsDirectConnectionTestFromLaunchOptions();
        rejectsUnknownLaunchOption();
        closesApplicationWhenWindowIsClosing();
        closesTrayWhenWindowIsClosing();
    }

    private static void defaultLaunchOptionsUseRustDeskJavaStore() {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[0]);

        TestSupport.assertEquals(RustDeskJavaRewriteApp.defaultProfileStorePath(), options.profileStorePath(), "default profile store path");
        TestSupport.assertEquals(RustDeskJavaRewriteApp.defaultDirectAccessSettingsPath(), options.directAccessSettingsPath(), "default direct access settings path");
        TestSupport.assertEquals(RustDeskJavaRewriteApp.defaultFileDownloadDirectory(), options.fileDownloadDirectory(), "default file download directory");
    }

    private static void parsesExplicitStorePaths() {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--profile-store=/tmp/rustdesk-java/profiles.properties",
                "--direct-access-settings=/tmp/rustdesk-java/options.properties"
        });

        TestSupport.assertEquals(
                Path.of("/tmp/rustdesk-java/profiles.properties"),
                options.profileStorePath(),
                "explicit profile store path");
        TestSupport.assertEquals(
                Path.of("/tmp/rustdesk-java/options.properties"),
                options.directAccessSettingsPath(),
                "explicit direct access settings path");
    }

    private static void parsesExplicitFileDownloadDirectory() {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--file-download-dir=/tmp/rustdesk-java/downloads"
        });

        TestSupport.assertEquals(
                Path.of("/tmp/rustdesk-java/downloads"),
                options.fileDownloadDirectory(),
                "explicit file download directory");
    }

    private static void parsesHelp() {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--help"
        });

        TestSupport.assertEquals(RustDeskJavaRewriteApp.LaunchAction.HELP, options.action(), "help action");
    }

    private static void parsesConfigureDirectAccess() {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--configure-direct-access",
                "--direct-access-port=22000",
                "--direct-access-token=secret-code",
                "--direct-access-allowed-profile-ids=office-host,lab-host"
        });

        TestSupport.assertEquals(
                RustDeskJavaRewriteApp.LaunchAction.CONFIGURE_DIRECT_ACCESS,
                options.action(),
                "configure direct access action");
        TestSupport.assertEquals(22000, options.directAccessPort(), "direct access port");
        TestSupport.assertEquals("secret-code", options.directAccessToken(), "direct access token");
        TestSupport.assertEquals(
                java.util.List.of("office-host", "lab-host"),
                options.directAccessAllowedProfileIds(),
                "direct access allowed profile ids");
    }

    private static void parsesSaveProfile() {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--save-profile",
                "--profile-id=office-host",
                "--profile-name=Office Host",
                "--profile-target=192.168.1.50:21118",
                "--profile-access-token=secret-code"
        });

        TestSupport.assertEquals(
                RustDeskJavaRewriteApp.LaunchAction.SAVE_PROFILE,
                options.action(),
                "save profile action");
        TestSupport.assertEquals("office-host", options.workspaceProfileId(), "profile id");
        TestSupport.assertEquals("Office Host", options.workspaceProfileName(), "profile name");
        TestSupport.assertEquals("192.168.1.50:21118", options.workspaceProfileTarget(), "profile target");
        TestSupport.assertEquals("secret-code", options.workspaceProfileAccessToken(), "profile access token");
    }

    private static void parsesListProfiles() {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--list-profiles"
        });

        TestSupport.assertEquals(
                RustDeskJavaRewriteApp.LaunchAction.LIST_PROFILES,
                options.action(),
                "list profiles action");
    }

    private static void parsesDeleteProfile() {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--delete-profile",
                "--profile-id=office-host"
        });

        TestSupport.assertEquals(
                RustDeskJavaRewriteApp.LaunchAction.DELETE_PROFILE,
                options.action(),
                "delete profile action");
        TestSupport.assertEquals("office-host", options.workspaceProfileId(), "profile id");
    }

    private static void parsesInstallMacosAutostart() {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--install-macos-autostart=/Applications/RustDesk Java/rustdesk-java-rewrite.jar"
        });

        TestSupport.assertEquals(
                RustDeskJavaRewriteApp.LaunchAction.INSTALL_MACOS_AUTOSTART,
                options.action(),
                "install macos autostart action");
        TestSupport.assertEquals(
                Path.of("/Applications/RustDesk Java/rustdesk-java-rewrite.jar"),
                options.autostartJarPath(),
                "install macos autostart jar path");
    }

    private static void parsesUninstallMacosAutostart() {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--uninstall-macos-autostart"
        });

        TestSupport.assertEquals(
                RustDeskJavaRewriteApp.LaunchAction.UNINSTALL_MACOS_AUTOSTART,
                options.action(),
                "uninstall macos autostart action");
    }

    private static void parsesInstallLinuxUserService() {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--install-linux-user-service=/opt/rustdesk-java/rewrite.jar"
        });

        TestSupport.assertEquals(
                RustDeskJavaRewriteApp.LaunchAction.INSTALL_LINUX_USER_SERVICE,
                options.action(),
                "install linux user service action");
        TestSupport.assertEquals(
                Path.of("/opt/rustdesk-java/rewrite.jar"),
                options.serviceJarPath(),
                "install linux user service jar path");
    }

    private static void parsesUninstallLinuxUserService() {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--uninstall-linux-user-service"
        });

        TestSupport.assertEquals(
                RustDeskJavaRewriteApp.LaunchAction.UNINSTALL_LINUX_USER_SERVICE,
                options.action(),
                "uninstall linux user service action");
    }

    private static void parsesHostService() {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--host-service"
        });

        TestSupport.assertEquals(
                RustDeskJavaRewriteApp.LaunchAction.HOST_SERVICE,
                options.action(),
                "host service action");
    }

    private static void parsesHostPermissionCheck() {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--host-permission-check"
        });

        TestSupport.assertEquals(
                RustDeskJavaRewriteApp.LaunchAction.HOST_PERMISSION_CHECK,
                options.action(),
                "host permission check action");
    }

    private static void parsesHostPermissionGuide() {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--host-permission-guide"
        });

        TestSupport.assertEquals(
                RustDeskJavaRewriteApp.LaunchAction.HOST_PERMISSION_GUIDE,
                options.action(),
                "host permission guide action");
    }

    private static void parsesUiStartupSmokeTest() {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--ui-startup-smoke-test"
        });

        TestSupport.assertEquals(
                RustDeskJavaRewriteApp.LaunchAction.UI_STARTUP_SMOKE_TEST,
                options.action(),
                "ui startup smoke test action");
    }

    private static void parsesDeploymentReadinessCheck() {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--deployment-readiness-check"
        });

        TestSupport.assertEquals(
                RustDeskJavaRewriteApp.LaunchAction.DEPLOYMENT_READINESS_CHECK,
                options.action(),
                "deployment readiness check action");
    }

    private static void parsesWriteLanVerificationTemplate() {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--write-lan-verification-template=/tmp/rustdesk-java/lan-verification.md"
        });

        TestSupport.assertEquals(
                RustDeskJavaRewriteApp.LaunchAction.WRITE_LAN_VERIFICATION_TEMPLATE,
                options.action(),
                "write LAN verification template action");
        TestSupport.assertEquals(
                Path.of("/tmp/rustdesk-java/lan-verification.md"),
                options.lanVerificationTemplatePath(),
                "LAN verification template path");
    }

    private static void parsesVerifyLanVerificationRecord() {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--verify-lan-verification-record=/tmp/rustdesk-java/lan-verification.md"
        });

        TestSupport.assertEquals(
                RustDeskJavaRewriteApp.LaunchAction.VERIFY_LAN_VERIFICATION_RECORD,
                options.action(),
                "verify LAN verification record action");
        TestSupport.assertEquals(
                Path.of("/tmp/rustdesk-java/lan-verification.md"),
                options.lanVerificationRecordPath(),
                "LAN verification record path");
    }

    private static void parsesProjectCompletionAudit() {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--project-completion-audit=/tmp/rustdesk-java/lan-verification.md"
        });

        TestSupport.assertEquals(
                RustDeskJavaRewriteApp.LaunchAction.PROJECT_COMPLETION_AUDIT,
                options.action(),
                "project completion audit action");
        TestSupport.assertEquals(
                Path.of("/tmp/rustdesk-java/lan-verification.md"),
                options.projectCompletionAuditRecordPath(),
                "project completion audit record path");
    }

    private static void parsesDirectSelfTest() {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--direct-self-test"
        });

        TestSupport.assertEquals(
                RustDeskJavaRewriteApp.LaunchAction.DIRECT_SELF_TEST,
                options.action(),
                "direct self test action");
    }

    private static void parsesDirectWorkflowSelfTest() {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--direct-workflow-self-test"
        });

        TestSupport.assertEquals(
                RustDeskJavaRewriteApp.LaunchAction.DIRECT_WORKFLOW_SELF_TEST,
                options.action(),
                "direct workflow self test action");
    }

    private static void parsesDirectWorkflowHost() {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--direct-workflow-host",
                "--direct-access-port=22000",
                "--direct-access-token=secret-code"
        });

        TestSupport.assertEquals(
                RustDeskJavaRewriteApp.LaunchAction.DIRECT_WORKFLOW_HOST,
                options.action(),
                "direct workflow host action");
        TestSupport.assertEquals(22000, options.directAccessPort(), "direct workflow host port");
        TestSupport.assertEquals("secret-code", options.directAccessToken(), "direct workflow host token");
    }

    private static void parsesDirectWorkflowClient() {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--direct-workflow-client=10.0.0.8:22000",
                "--direct-connection-token=secret-code"
        });

        TestSupport.assertEquals(
                RustDeskJavaRewriteApp.LaunchAction.DIRECT_WORKFLOW_CLIENT,
                options.action(),
                "direct workflow client action");
        TestSupport.assertEquals("10.0.0.8:22000", options.directWorkflowClientTarget(), "direct workflow client target");
        TestSupport.assertEquals("secret-code", options.directConnectionToken(), "direct workflow client token");
    }

    private static void parsesDirectRunnerWorkflowSelfTest() {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--direct-runner-workflow-self-test"
        });

        TestSupport.assertEquals(
                RustDeskJavaRewriteApp.LaunchAction.DIRECT_RUNNER_WORKFLOW_SELF_TEST,
                options.action(),
                "direct runner workflow self test action");
    }

    private static void parsesDirectConnectionTest() {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--direct-connection-test=10.0.0.8:21118",
                "--direct-connection-token=secret-code"
        });

        TestSupport.assertEquals(
                RustDeskJavaRewriteApp.LaunchAction.DIRECT_CONNECTION_TEST,
                options.action(),
                "direct connection test action");
        TestSupport.assertEquals("10.0.0.8:21118", options.directConnectionTarget(), "direct connection target");
        TestSupport.assertEquals("secret-code", options.directConnectionToken(), "direct connection token");
    }

    private static void installsMacosAutostartFromLaunchOptions() throws IOException {
        Path dir = Files.createTempDirectory("rustdesk-java-launchagents");
        MacLaunchAgentAutostart autostart = new MacLaunchAgentAutostart(dir);
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--profile-store=/tmp/rustdesk-java/profiles.properties",
                "--direct-access-settings=/tmp/rustdesk-java/options.properties",
                "--file-download-dir=/tmp/rustdesk-java/downloads",
                "--install-macos-autostart=/tmp/rustdesk-java/rewrite.jar"
        });

        TestSupport.assertTrue(
                RustDeskJavaRewriteApp.runAutostartAction(options, autostart, Path.of("/tmp/java")),
                "autostart install action handled");

        String content = Files.readString(dir.resolve("com.rustdesk.java-rewrite.plist"));
        TestSupport.assertTrue(content.contains("<string>/tmp/java</string>"), "java executable");
        TestSupport.assertTrue(content.contains("<string>/tmp/rustdesk-java/rewrite.jar</string>"), "jar path");
        TestSupport.assertTrue(
                content.contains("<string>--direct-access-settings=/tmp/rustdesk-java/options.properties</string>"),
                "direct access settings path");
        TestSupport.assertTrue(content.contains("<string>--host-service</string>"), "host service argument");
    }

    private static void uninstallsMacosAutostartFromLaunchOptions() throws IOException {
        Path dir = Files.createTempDirectory("rustdesk-java-launchagents");
        MacLaunchAgentAutostart autostart = new MacLaunchAgentAutostart(dir);
        RustDeskJavaRewriteApp.LaunchOptions installOptions = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--install-macos-autostart=/tmp/rustdesk-java/rewrite.jar"
        });
        RustDeskJavaRewriteApp.LaunchOptions uninstallOptions = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--uninstall-macos-autostart"
        });

        RustDeskJavaRewriteApp.runAutostartAction(installOptions, autostart, Path.of("/tmp/java"));
        TestSupport.assertTrue(
                RustDeskJavaRewriteApp.runAutostartAction(uninstallOptions, autostart, Path.of("/tmp/java")),
                "autostart uninstall action handled");

        TestSupport.assertFalse(autostart.isInstalled("com.rustdesk.java-rewrite"), "autostart plist removed");
    }

    private static void ignoresUnrelatedMacosAutostartAction() throws IOException {
        Path dir = Files.createTempDirectory("rustdesk-java-launchagents");
        MacLaunchAgentAutostart autostart = new MacLaunchAgentAutostart(dir);
        RustDeskJavaRewriteApp.LaunchOptions installOptions = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--install-macos-autostart=/tmp/rustdesk-java/rewrite.jar"
        });
        RustDeskJavaRewriteApp.LaunchOptions permissionCheckOptions = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--host-permission-check"
        });

        RustDeskJavaRewriteApp.runAutostartAction(installOptions, autostart, Path.of("/tmp/java"));

        TestSupport.assertFalse(
                RustDeskJavaRewriteApp.runAutostartAction(permissionCheckOptions, autostart, Path.of("/tmp/java")),
                "unrelated action not handled by macos autostart");
        TestSupport.assertTrue(autostart.isInstalled("com.rustdesk.java-rewrite"), "autostart plist left installed");
    }

    private static void installsLinuxUserServiceFromLaunchOptions() throws IOException {
        Path dir = Files.createTempDirectory("rustdesk-java-systemd-user");
        LinuxSystemdUserService service = new LinuxSystemdUserService(dir);
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--profile-store=/tmp/rustdesk-java/profiles.properties",
                "--direct-access-settings=/tmp/rustdesk-java/options.properties",
                "--file-download-dir=/tmp/rustdesk-java/downloads",
                "--install-linux-user-service=/tmp/rustdesk-java/rewrite.jar"
        });

        TestSupport.assertTrue(
                RustDeskJavaRewriteApp.runLinuxUserServiceAction(options, service, Path.of("/tmp/java")),
                "linux user service install action handled");

        String content = Files.readString(dir.resolve("rustdesk-java-rewrite.service"));
        TestSupport.assertTrue(content.contains("'/tmp/java'"), "java executable");
        TestSupport.assertTrue(content.contains("'/tmp/rustdesk-java/rewrite.jar'"), "jar path");
        TestSupport.assertTrue(content.contains("'--host-service'"), "host service argument");
    }

    private static void uninstallsLinuxUserServiceFromLaunchOptions() throws IOException {
        Path dir = Files.createTempDirectory("rustdesk-java-systemd-user");
        LinuxSystemdUserService service = new LinuxSystemdUserService(dir);
        RustDeskJavaRewriteApp.LaunchOptions installOptions = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--install-linux-user-service=/tmp/rustdesk-java/rewrite.jar"
        });
        RustDeskJavaRewriteApp.LaunchOptions uninstallOptions = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--uninstall-linux-user-service"
        });

        RustDeskJavaRewriteApp.runLinuxUserServiceAction(installOptions, service, Path.of("/tmp/java"));
        TestSupport.assertTrue(
                RustDeskJavaRewriteApp.runLinuxUserServiceAction(uninstallOptions, service, Path.of("/tmp/java")),
                "linux user service uninstall action handled");

        TestSupport.assertFalse(service.isInstalled("rustdesk-java-rewrite"), "linux user service unit removed");
    }

    private static void runsHelpFromLaunchOptions() {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--help"
        });
        StringBuilder output = new StringBuilder();

        TestSupport.assertTrue(
                RustDeskJavaRewriteApp.runHelpAction(options, output::append),
                "help action handled");

        TestSupport.assertTrue(output.toString().contains("--host-service"), "help includes host service");
        TestSupport.assertTrue(output.toString().contains("--save-profile"), "help includes save profile");
        TestSupport.assertTrue(output.toString().contains("--profile-target"), "help includes profile target");
        TestSupport.assertTrue(output.toString().contains("--configure-direct-access"), "help includes configure direct access");
        TestSupport.assertTrue(output.toString().contains("--direct-access-port"), "help includes direct access port");
        TestSupport.assertTrue(output.toString().contains("--host-permission-check"), "help includes permission check");
        TestSupport.assertTrue(output.toString().contains("--host-permission-guide"), "help includes permission guide");
        TestSupport.assertTrue(output.toString().contains("--direct-runner-workflow-self-test"), "help includes runner self test");
    }

    private static void configuresDirectAccessFromLaunchOptions() throws IOException {
        Path store = Files.createTempDirectory("rustdesk-java-configure-direct-access").resolve("options.properties");
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--direct-access-settings=" + store,
                "--configure-direct-access",
                "--direct-access-port=22000",
                "--direct-access-token=secret-code",
                "--direct-access-allowed-profile-ids=office-host,lab-host"
        });

        TestSupport.assertTrue(
                RustDeskJavaRewriteApp.runConfigureDirectAccessAction(options),
                "configure direct access action handled");

        String content = Files.readString(store);
        TestSupport.assertTrue(content.contains("direct-server=true"), "direct access enabled");
        TestSupport.assertTrue(content.contains("direct-access-port=22000"), "direct access port saved");
        TestSupport.assertTrue(content.contains("direct-access-token=secret-code"), "direct access token saved");
        TestSupport.assertTrue(
                content.contains("direct-access-allowed-profile-ids=office-host,lab-host"),
                "direct access allowlist saved");
    }

    private static void savesProfileFromLaunchOptions() throws IOException {
        Path store = Files.createTempDirectory("rustdesk-java-save-profile").resolve("profiles.properties");
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--profile-store=" + store,
                "--save-profile",
                "--profile-id=office-host",
                "--profile-name=Office Host",
                "--profile-target=192.168.1.50:21118",
                "--profile-access-token=secret-code"
        });

        TestSupport.assertTrue(
                RustDeskJavaRewriteApp.runSaveProfileAction(options),
                "save profile action handled");

        String content = Files.readString(store);
        TestSupport.assertTrue(content.contains("profiles.count=3"), "profile count saved");
        TestSupport.assertTrue(content.contains("profiles.2.id=office-host"), "profile id saved");
        TestSupport.assertTrue(content.contains("profiles.2.name=Office Host"), "profile name saved");
        TestSupport.assertTrue(content.contains("profiles.2.target=192.168.1.50\\:21118"), "profile target saved");
        TestSupport.assertTrue(content.contains("profiles.2.access-token=secret-code"), "profile access token saved");
    }

    private static void listsProfilesFromLaunchOptions() throws IOException {
        Path store = Files.createTempDirectory("rustdesk-java-list-profile").resolve("profiles.properties");
        RustDeskJavaRewriteApp.runSaveProfileAction(RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--profile-store=" + store,
                "--save-profile",
                "--profile-id=office-host",
                "--profile-name=Office Host",
                "--profile-target=192.168.1.50:21118",
                "--profile-access-token=secret-code"
        }));
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--profile-store=" + store,
                "--list-profiles"
        });
        StringBuilder output = new StringBuilder();

        TestSupport.assertTrue(
                RustDeskJavaRewriteApp.runListProfilesAction(options, output::append),
                "list profiles action handled");

        String content = output.toString();
        TestSupport.assertTrue(content.contains("office-host"), "profile id listed");
        TestSupport.assertTrue(content.contains("Office Host"), "profile name listed");
        TestSupport.assertTrue(content.contains("192.168.1.50:21118"), "profile target listed");
        TestSupport.assertFalse(content.contains("secret-code"), "profile token hidden");
    }

    private static void deletesProfileFromLaunchOptions() throws IOException {
        Path store = Files.createTempDirectory("rustdesk-java-delete-profile").resolve("profiles.properties");
        RustDeskJavaRewriteApp.runSaveProfileAction(RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--profile-store=" + store,
                "--save-profile",
                "--profile-id=office-host",
                "--profile-name=Office Host",
                "--profile-target=192.168.1.50:21118",
                "--profile-access-token=secret-code"
        }));
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--profile-store=" + store,
                "--delete-profile",
                "--profile-id=office-host"
        });

        TestSupport.assertTrue(
                RustDeskJavaRewriteApp.runDeleteProfileAction(options),
                "delete profile action handled");

        String content = Files.readString(store);
        TestSupport.assertTrue(content.contains("profiles.count=2"), "profile count updated");
        TestSupport.assertFalse(content.contains("office-host"), "profile id deleted");
    }

    private static void runsHostServiceFromLaunchOptions() throws IOException, InterruptedException {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--host-service"
        });
        RecordingHostServiceController controller = new RecordingHostServiceController();
        HeadlessHostService service = new HeadlessHostService(controller);

        TestSupport.assertTrue(
                RustDeskJavaRewriteApp.runHostServiceAction(options, service, () -> {
                }),
                "host service action handled");

        TestSupport.assertTrue(controller.started, "host service started");
        TestSupport.assertTrue(controller.closed, "host service closed");
    }

    private static void runsHostPermissionCheckFromLaunchOptions() throws IOException {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--host-permission-check"
        });
        RecordingHostPermissionDiagnostics diagnostics = new RecordingHostPermissionDiagnostics();

        TestSupport.assertTrue(
                RustDeskJavaRewriteApp.runHostPermissionCheckAction(options, diagnostics),
                "host permission check action handled");

        TestSupport.assertTrue(diagnostics.checked, "host permissions checked");
    }

    private static void runsHostPermissionGuideFromLaunchOptions() {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--host-permission-guide"
        });
        StringBuilder output = new StringBuilder();

        TestSupport.assertTrue(
                RustDeskJavaRewriteApp.runHostPermissionGuideAction(options, output::append),
                "host permission guide action handled");

        String content = output.toString();
        TestSupport.assertTrue(content.contains("Host Permission Guide"), "guide heading");
        TestSupport.assertTrue(content.contains("macOS"), "guide includes macOS");
        TestSupport.assertTrue(content.contains("Screen Recording"), "guide includes screen recording");
        TestSupport.assertTrue(content.contains("Accessibility"), "guide includes accessibility");
        TestSupport.assertTrue(content.contains("firewall"), "guide includes firewall");
        TestSupport.assertTrue(content.contains("--host-permission-check"), "guide links permission check");
    }

    private static void runsUiStartupSmokeTestFromLaunchOptions() throws Exception {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--ui-startup-smoke-test"
        });
        RecordingDirectSelfTestRunner runner = new RecordingDirectSelfTestRunner();

        TestSupport.assertTrue(
                RustDeskJavaRewriteApp.runUiStartupSmokeTestAction(options, runner),
                "ui startup smoke test action handled");

        TestSupport.assertTrue(runner.ran, "ui startup smoke test ran");
    }

    private static void runsDeploymentReadinessCheckFromLaunchOptions() throws Exception {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--deployment-readiness-check"
        });
        StringBuilder output = new StringBuilder();

        TestSupport.assertTrue(
                RustDeskJavaRewriteApp.runDeploymentReadinessCheckAction(
                        options,
                        () -> new DeploymentReadinessCheck.Report(true, java.util.List.of("ready")),
                        output::append),
                "deployment readiness action handled");

        TestSupport.assertTrue(output.toString().contains("ready"), "deployment readiness report output");
    }

    private static void writesLanVerificationTemplateFromLaunchOptions() throws Exception {
        Path target = Files.createTempDirectory("rustdesk-java-lan-template-action").resolve("lan-verification.md");
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--write-lan-verification-template=" + target
        });

        TestSupport.assertTrue(
                RustDeskJavaRewriteApp.runWriteLanVerificationTemplateAction(options),
                "write LAN verification template action handled");

        TestSupport.assertTrue(Files.readString(target).contains("# RustDesk Java LAN Verification"), "template written");
    }

    private static void verifiesLanVerificationRecordFromLaunchOptions() throws Exception {
        Path record = Files.createTempDirectory("rustdesk-java-lan-record-action").resolve("lan-verification.md");
        Files.writeString(record, completedLanVerificationRecord());
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--verify-lan-verification-record=" + record
        });
        StringBuilder output = new StringBuilder();

        TestSupport.assertTrue(
                RustDeskJavaRewriteApp.runVerifyLanVerificationRecordAction(options, output::append),
                "verify LAN verification record action handled");

        TestSupport.assertTrue(output.toString().contains("LAN verification record: valid"), "verification output");
    }

    private static void runsProjectCompletionAuditFromLaunchOptions() throws Exception {
        Path record = Files.createTempDirectory("rustdesk-java-completion-audit-action").resolve("lan-verification.md");
        Files.writeString(record, completedLanVerificationRecord());
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--project-completion-audit=" + record
        });
        StringBuilder output = new StringBuilder();

        TestSupport.assertTrue(
                RustDeskJavaRewriteApp.runProjectCompletionAuditAction(
                        options,
                        () -> new ProjectCompletionAudit.Report(true, java.util.List.of("project-completion: ready")),
                        output::append),
                "project completion audit action handled");

        TestSupport.assertTrue(output.toString().contains("project-completion: ready"), "completion audit output");
    }

    private static String completedLanVerificationRecord() {
        return LanVerificationTemplate.markdown()
                .replace("- Owner:", "- Owner: QA")
                .replace("- Date:", "- Date: 2026-06-28")
                .replace("- Java version:", "- Java version: OpenJDK 26")
                .replace("- Git revision:", "- Git revision: abc123")
                .replace("- Packaged jar path:", "- Packaged jar path: build/dist/rustdesk-java-rewrite.jar")
                .replace("- Hostname:", "- Hostname: host-lan")
                .replace("- OS/version:", "- OS/version: macOS")
                .replace("- Host IP:", "- Host IP: 192.168.1.50")
                .replace("- Direct IP port:", "- Direct IP port: 21118")
                .replace("- Client IP:", "- Client IP: 192.168.1.51")
                .replace("- Network path to host:", "- Network path to host: same subnet")
                .replace("- Result:", "- Result: passed")
                .replace("- Output summary:", "- Output summary: command output reviewed")
                .replace("| Screen rendering | Client displays current host screen and updates after host screen changes |  |  |",
                        "| Screen rendering | Client displays current host screen and updates after host screen changes | PASS | screenshot reviewed |")
                .replace("| Remote input | Client mouse move/click and keyboard input affect host app |  |  |",
                        "| Remote input | Client mouse move/click and keyboard input affect host app | PASS | host app changed |")
                .replace("| Clipboard | Text copied on one side arrives on the other side |  |  |",
                        "| Clipboard | Text copied on one side arrives on the other side | PASS | text matched |")
                .replace("| File transfer | File upload/download completes with matching name and content |  |  |",
                        "| File transfer | File upload/download completes with matching name and content | PASS | checksum matched |")
                .replace("| Audio | Host audio is received and played on client, or limitation is explicitly accepted |  |  |",
                        "| Audio | Host audio is received and played on client, or limitation is explicitly accepted | ACCEPTED | no audio device on host |")
                .replace("- [ ] Full local verification passed from a clean checkout.",
                        "- [x] Full local verification passed from a clean checkout.")
                .replace("- [ ] Packaged jar configured profiles/settings, ran diagnostics, and started Swing UI.",
                        "- [x] Packaged jar configured profiles/settings, ran diagnostics, and started Swing UI.")
                .replace("- [ ] Host service accepted and served a real remote client on another machine.",
                        "- [x] Host service accepted and served a real remote client on another machine.")
                .replace("- [ ] Screen, input, clipboard, file transfer, and audio workflows were verified on a real LAN.",
                        "- [x] Screen, input, clipboard, file transfer, and audio workflows were verified on a real LAN.")
                .replace("- [ ] Remaining gaps were implemented or explicitly accepted as out of scope.",
                        "- [x] Remaining gaps were implemented or explicitly accepted as out of scope.")
                .replace("Decision:", "Decision: ACCEPTED");
    }

    private static void runsDirectSelfTestFromLaunchOptions() throws Exception {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--direct-self-test"
        });
        RecordingDirectSelfTestRunner runner = new RecordingDirectSelfTestRunner();

        TestSupport.assertTrue(
                RustDeskJavaRewriteApp.runDirectSelfTestAction(options, runner),
                "direct self test action handled");

        TestSupport.assertTrue(runner.ran, "direct self test ran");
    }

    private static void runsDirectWorkflowSelfTestFromLaunchOptions() throws Exception {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--direct-workflow-self-test"
        });
        RecordingDirectSelfTestRunner runner = new RecordingDirectSelfTestRunner();

        TestSupport.assertTrue(
                RustDeskJavaRewriteApp.runDirectWorkflowSelfTestAction(options, runner),
                "direct workflow self test action handled");

        TestSupport.assertTrue(runner.ran, "direct workflow self test ran");
    }

    private static void runsDirectWorkflowHostFromLaunchOptions() throws Exception {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--direct-workflow-host"
        });
        RecordingDirectSelfTestRunner runner = new RecordingDirectSelfTestRunner();
        StringBuilder output = new StringBuilder();

        TestSupport.assertTrue(
                RustDeskJavaRewriteApp.runDirectWorkflowHostAction(options, runner, output::append),
                "direct workflow host action handled");

        TestSupport.assertTrue(runner.ran, "direct workflow host ran");
        TestSupport.assertTrue(output.toString().contains("Direct IP workflow host: ok"), "direct workflow host output");
        TestSupport.assertTrue(output.toString().contains("screen=true"), "direct workflow host screen output");
    }

    private static void runsDirectWorkflowClientFromLaunchOptions() throws Exception {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--direct-workflow-client=10.0.0.8:22000",
                "--direct-connection-token=secret-code"
        });
        RecordingDirectWorkflowClientFactory factory = new RecordingDirectWorkflowClientFactory();
        StringBuilder output = new StringBuilder();

        TestSupport.assertTrue(
                RustDeskJavaRewriteApp.runDirectWorkflowClientAction(options, factory, output::append),
                "direct workflow client action handled");

        TestSupport.assertEquals("10.0.0.8:22000", factory.target, "workflow client target");
        TestSupport.assertEquals("secret-code", factory.accessToken, "workflow client token");
        TestSupport.assertTrue(factory.runner.ran, "direct workflow client ran");
        TestSupport.assertTrue(output.toString().contains("Direct IP workflow client: ok"), "direct workflow client output");
        TestSupport.assertTrue(output.toString().contains("audio=true"), "direct workflow client audio output");
    }

    private static void runsDirectRunnerWorkflowSelfTestFromLaunchOptions() throws Exception {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--direct-runner-workflow-self-test"
        });
        RecordingDirectSelfTestRunner runner = new RecordingDirectSelfTestRunner();

        TestSupport.assertTrue(
                RustDeskJavaRewriteApp.runDirectRunnerWorkflowSelfTestAction(options, runner),
                "direct runner workflow self test action handled");

        TestSupport.assertTrue(runner.ran, "direct runner workflow self test ran");
    }

    private static void runsDirectConnectionTestFromLaunchOptions() throws Exception {
        RustDeskJavaRewriteApp.LaunchOptions options = RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {
                "--direct-connection-test=10.0.0.8:21118",
                "--direct-connection-token=secret-code"
        });
        RecordingDirectConnectionTestFactory factory = new RecordingDirectConnectionTestFactory();

        TestSupport.assertTrue(
                RustDeskJavaRewriteApp.runDirectConnectionTestAction(options, factory),
                "direct connection test action handled");

        TestSupport.assertEquals("10.0.0.8:21118", factory.target, "factory target");
        TestSupport.assertEquals("secret-code", factory.accessToken, "factory token");
        TestSupport.assertTrue(factory.runner.ran, "direct connection test ran");
    }

    private static void rejectsUnknownLaunchOption() {
        TestSupport.assertThrows(
                IllegalArgumentException.class,
                () -> RustDeskJavaRewriteApp.parseLaunchOptions(new String[] {"--unknown"}),
                "unknown launch option");
    }

    private static void closesApplicationWhenWindowIsClosing() {
        RecordingCloseable application = new RecordingCloseable();
        WindowAdapter listener = RustDeskJavaRewriteApp.closeApplicationOnWindowClosing(application);

        listener.windowClosing(null);

        TestSupport.assertTrue(application.closed, "application closed");
    }

    private static void closesTrayWhenWindowIsClosing() {
        RecordingCloseable application = new RecordingCloseable();
        RecordingCloseable tray = new RecordingCloseable();
        WindowAdapter listener = RustDeskJavaRewriteApp.closeApplicationOnWindowClosing(application, tray);

        listener.windowClosing(null);

        TestSupport.assertTrue(application.closed, "application closed");
        TestSupport.assertTrue(tray.closed, "tray closed");
    }

    private static final class RecordingCloseable implements AutoCloseable {
        private boolean closed;

        @Override
        public void close() {
            closed = true;
        }
    }

    private static final class RecordingHostServiceController implements HostServiceController {
        private boolean started;
        private boolean closed;

        @Override
        public void start() {
            started = true;
        }

        @Override
        public boolean isRunning() {
            return true;
        }

        @Override
        public int port() {
            return 22000;
        }

        @Override
        public void close() {
            closed = true;
        }
    }

    private static final class RecordingHostPermissionDiagnostics implements HostPermissionDiagnostics {
        private boolean checked;

        @Override
        public void checkHostCapabilities() {
            checked = true;
        }
    }

    private static final class RecordingDirectSelfTestRunner implements DirectSelfTestRunner {
        private boolean ran;

        @Override
        public void run() {
            ran = true;
        }
    }

    private static final class RecordingDirectConnectionTestFactory implements DirectConnectionTestFactory {
        private String target;
        private String accessToken;
        private RecordingDirectSelfTestRunner runner;

        @Override
        public DirectSelfTestRunner create(String target, String accessToken) {
            this.target = target;
            this.accessToken = accessToken;
            runner = new RecordingDirectSelfTestRunner();
            return runner;
        }
    }

    private static final class RecordingDirectWorkflowClientFactory implements DirectWorkflowClientFactory {
        private String target;
        private String accessToken;
        private RecordingDirectSelfTestRunner runner;

        @Override
        public DirectSelfTestRunner create(String target, String accessToken) {
            this.target = target;
            this.accessToken = accessToken;
            runner = new RecordingDirectSelfTestRunner();
            return runner;
        }
    }
}
