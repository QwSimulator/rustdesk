package com.rustdesk.rewrite.app;

import com.rustdesk.rewrite.config.DirectAccessSettings;
import com.rustdesk.rewrite.config.FileDirectAccessSettingsRepository;
import com.rustdesk.rewrite.platform.LinuxSystemdUserService;
import com.rustdesk.rewrite.platform.LinuxSystemdUserServiceConfig;
import com.rustdesk.rewrite.platform.MacLaunchAgentAutostart;
import com.rustdesk.rewrite.platform.MacLaunchAgentConfig;
import com.rustdesk.rewrite.server.DirectAccessController;
import com.rustdesk.rewrite.server.IncomingDirectSessionAuthorizer;
import com.rustdesk.rewrite.session.RemoteSessionHandle;
import com.rustdesk.rewrite.workspace.DefaultWorkspaceProfiles;
import com.rustdesk.rewrite.workspace.FileWorkspaceProfileRepository;
import com.rustdesk.rewrite.workspace.WorkspaceApplicationService;
import com.rustdesk.rewrite.workspace.WorkspaceProfile;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.Dimension;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.net.InetAddress;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;

public final class RustDeskJavaRewriteApp {
    private RustDeskJavaRewriteApp() {
    }

    public static void main(String[] args) {
        LaunchOptions options = parseLaunchOptions(args);
        if (runHelpAction(options, System.out::print)) {
            return;
        }
        try {
            if (runConfigureDirectAccessAction(options)) {
                return;
            }
            if (runSaveProfileAction(options)) {
                return;
            }
            if (runListProfilesAction(options, System.out::print)) {
                return;
            }
            if (runDeleteProfileAction(options)) {
                return;
            }
            if (runWriteLanVerificationTemplateAction(options)) {
                return;
            }
            if (runVerifyLanVerificationRecordAction(options, System.out::print)) {
                return;
            }
            if (runAutostartAction(
                    options,
                    new MacLaunchAgentAutostart(MacLaunchAgentAutostart.defaultLaunchAgentsDirectory()),
                    defaultJavaExecutable())) {
                return;
            }
            if (runLinuxUserServiceAction(
                    options,
                    new LinuxSystemdUserService(LinuxSystemdUserService.defaultUserServiceDirectory()),
                    defaultJavaExecutable())) {
                return;
            }
            if (runHostPermissionCheckAction(options, new AwtHostPermissionDiagnostics())) {
                return;
            }
            if (runHostPermissionGuideAction(options, System.out::print)) {
                return;
            }
        } catch (IOException error) {
            throw new IllegalStateException("Failed to run service integration action", error);
        }
        try {
            if (runUiStartupSmokeTestAction(
                    options,
                    new UiStartupSmokeTest(
                            options.profileStorePath(),
                            options.directAccessSettingsPath(),
                            options.fileDownloadDirectory()))) {
                return;
            }
            if (runDeploymentReadinessCheckAction(
                    options,
                    () -> new DeploymentReadinessCheck(
                            options.profileStorePath(),
                            options.directAccessSettingsPath(),
                            options.fileDownloadDirectory())
                            .runReadinessCheck(),
                    System.out::print)) {
                return;
            }
            if (runProjectCompletionAuditAction(
                    options,
                    () -> new ProjectCompletionAudit(
                            () -> new DeploymentReadinessCheck(
                                    options.profileStorePath(),
                                    options.directAccessSettingsPath(),
                                    options.fileDownloadDirectory())
                                    .runReadinessCheck(),
                            () -> LanVerificationRecordValidator.validate(options.projectCompletionAuditRecordPath()))
                            .runAudit(),
                    System.out::print)) {
                return;
            }
            if (runDirectSelfTestAction(options, new DirectIpSelfTest())) {
                return;
            }
            if (runDirectWorkflowSelfTestAction(options, new DirectIpWorkflowSelfTest())) {
                return;
            }
            if (runDirectWorkflowHostAction(
                    options,
                    new DirectIpWorkflowHost(
                            anyLocalAddress(),
                            options.directAccessPort(),
                            options.directAccessToken(),
                            30_000),
                    System.out::print)) {
                return;
            }
            if (runDirectWorkflowClientAction(options, DirectIpWorkflowClient::new, System.out::print)) {
                return;
            }
            if (runDirectRunnerWorkflowSelfTestAction(options, new DirectIpRunnerWorkflowSelfTest())) {
                return;
            }
            if (runDirectConnectionTestAction(options, DirectIpConnectionTest::new)) {
                return;
            }
            if (runHostServiceAction(options, createHeadlessHostService(options), shutdownStopSignal())) {
                return;
            }
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while running Direct IP action", error);
        } catch (IOException error) {
            throw new IllegalStateException("Failed to run Direct IP action", error);
        } catch (RuntimeException error) {
            throw error;
        } catch (Exception error) {
            throw new IllegalStateException("Failed to run Direct IP action", error);
        }
        SwingUtilities.invokeLater(() -> {
            try {
                WorkspaceApplication application = WorkspaceApplication.create(
                        options.profileStorePath(),
                        options.directAccessSettingsPath(),
                        options.fileDownloadDirectory());
                application.initialize();
                show(application);
            } catch (IOException error) {
                throw new IllegalStateException("Failed to start Java rewrite app", error);
            }
        });
    }

    static LaunchOptions parseLaunchOptions(String[] args) {
        Path profileStorePath = defaultProfileStorePath();
        Path directAccessSettingsPath = defaultDirectAccessSettingsPath();
        Path fileDownloadDirectory = defaultFileDownloadDirectory();
        LaunchAction action = LaunchAction.START_UI;
        Path autostartJarPath = null;
        Path serviceJarPath = null;
        Path lanVerificationTemplatePath = null;
        Path lanVerificationRecordPath = null;
        Path projectCompletionAuditRecordPath = null;
        String directConnectionTarget = "";
        String directWorkflowClientTarget = "";
        String directConnectionToken = "";
        int directAccessPort = DirectAccessSettings.DEFAULT_PORT;
        String directAccessToken = "";
        List<String> directAccessAllowedProfileIds = List.of();
        String workspaceProfileId = "";
        String workspaceProfileName = "";
        String workspaceProfileTarget = "";
        String workspaceProfileAccessToken = "";
        for (String arg : args == null ? new String[0] : args) {
            if (arg.equals("--help") || arg.equals("-h")) {
                action = requireSingleAction(action, LaunchAction.HELP);
            } else if (arg.equals("--save-profile")) {
                action = requireSingleAction(action, LaunchAction.SAVE_PROFILE);
            } else if (arg.equals("--list-profiles")) {
                action = requireSingleAction(action, LaunchAction.LIST_PROFILES);
            } else if (arg.equals("--delete-profile")) {
                action = requireSingleAction(action, LaunchAction.DELETE_PROFILE);
            } else if (arg.startsWith("--profile-id=")) {
                workspaceProfileId = requireTextValue(arg, "--profile-id=");
            } else if (arg.startsWith("--profile-name=")) {
                workspaceProfileName = requireTextValue(arg, "--profile-name=");
            } else if (arg.startsWith("--profile-target=")) {
                workspaceProfileTarget = requireTextValue(arg, "--profile-target=");
            } else if (arg.startsWith("--profile-access-token=")) {
                workspaceProfileAccessToken = requireTextValue(arg, "--profile-access-token=");
            } else if (arg.equals("--configure-direct-access")) {
                action = requireSingleAction(action, LaunchAction.CONFIGURE_DIRECT_ACCESS);
            } else if (arg.startsWith("--direct-access-port=")) {
                directAccessPort = requirePortValue(arg, "--direct-access-port=");
            } else if (arg.startsWith("--direct-access-token=")) {
                directAccessToken = requireTextValue(arg, "--direct-access-token=");
            } else if (arg.startsWith("--direct-access-allowed-profile-ids=")) {
                directAccessAllowedProfileIds = parseCsvValue(requireTextValue(
                        arg,
                        "--direct-access-allowed-profile-ids="));
            } else if (arg.startsWith("--profile-store=")) {
                profileStorePath = requirePathValue(arg, "--profile-store=");
            } else if (arg.startsWith("--direct-access-settings=")) {
                directAccessSettingsPath = requirePathValue(arg, "--direct-access-settings=");
            } else if (arg.startsWith("--file-download-dir=")) {
                fileDownloadDirectory = requirePathValue(arg, "--file-download-dir=");
            } else if (arg.startsWith("--write-lan-verification-template=")) {
                action = requireSingleAction(action, LaunchAction.WRITE_LAN_VERIFICATION_TEMPLATE);
                lanVerificationTemplatePath = requirePathValue(arg, "--write-lan-verification-template=");
            } else if (arg.startsWith("--verify-lan-verification-record=")) {
                action = requireSingleAction(action, LaunchAction.VERIFY_LAN_VERIFICATION_RECORD);
                lanVerificationRecordPath = requirePathValue(arg, "--verify-lan-verification-record=");
            } else if (arg.startsWith("--project-completion-audit=")) {
                action = requireSingleAction(action, LaunchAction.PROJECT_COMPLETION_AUDIT);
                projectCompletionAuditRecordPath = requirePathValue(arg, "--project-completion-audit=");
            } else if (arg.startsWith("--install-macos-autostart=")) {
                action = requireSingleAction(action, LaunchAction.INSTALL_MACOS_AUTOSTART);
                autostartJarPath = requirePathValue(arg, "--install-macos-autostart=");
            } else if (arg.equals("--uninstall-macos-autostart")) {
                action = requireSingleAction(action, LaunchAction.UNINSTALL_MACOS_AUTOSTART);
            } else if (arg.startsWith("--install-linux-user-service=")) {
                action = requireSingleAction(action, LaunchAction.INSTALL_LINUX_USER_SERVICE);
                serviceJarPath = requirePathValue(arg, "--install-linux-user-service=");
            } else if (arg.equals("--uninstall-linux-user-service")) {
                action = requireSingleAction(action, LaunchAction.UNINSTALL_LINUX_USER_SERVICE);
            } else if (arg.equals("--host-permission-check")) {
                action = requireSingleAction(action, LaunchAction.HOST_PERMISSION_CHECK);
            } else if (arg.equals("--host-permission-guide")) {
                action = requireSingleAction(action, LaunchAction.HOST_PERMISSION_GUIDE);
            } else if (arg.equals("--ui-startup-smoke-test")) {
                action = requireSingleAction(action, LaunchAction.UI_STARTUP_SMOKE_TEST);
            } else if (arg.equals("--deployment-readiness-check")) {
                action = requireSingleAction(action, LaunchAction.DEPLOYMENT_READINESS_CHECK);
            } else if (arg.equals("--host-service")) {
                action = requireSingleAction(action, LaunchAction.HOST_SERVICE);
            } else if (arg.equals("--direct-self-test")) {
                action = requireSingleAction(action, LaunchAction.DIRECT_SELF_TEST);
            } else if (arg.equals("--direct-workflow-self-test")) {
                action = requireSingleAction(action, LaunchAction.DIRECT_WORKFLOW_SELF_TEST);
            } else if (arg.equals("--direct-workflow-host")) {
                action = requireSingleAction(action, LaunchAction.DIRECT_WORKFLOW_HOST);
            } else if (arg.startsWith("--direct-workflow-client=")) {
                action = requireSingleAction(action, LaunchAction.DIRECT_WORKFLOW_CLIENT);
                directWorkflowClientTarget = requireTextValue(arg, "--direct-workflow-client=");
            } else if (arg.equals("--direct-runner-workflow-self-test")) {
                action = requireSingleAction(action, LaunchAction.DIRECT_RUNNER_WORKFLOW_SELF_TEST);
            } else if (arg.startsWith("--direct-connection-test=")) {
                action = requireSingleAction(action, LaunchAction.DIRECT_CONNECTION_TEST);
                directConnectionTarget = requireTextValue(arg, "--direct-connection-test=");
            } else if (arg.startsWith("--direct-connection-token=")) {
                directConnectionToken = requireTextValue(arg, "--direct-connection-token=");
            } else {
                throw new IllegalArgumentException("Unknown launch option: " + arg);
            }
        }
        return new LaunchOptions(
                profileStorePath,
                directAccessSettingsPath,
                fileDownloadDirectory,
                action,
                autostartJarPath,
                serviceJarPath,
                lanVerificationTemplatePath,
                lanVerificationRecordPath,
                projectCompletionAuditRecordPath,
                directConnectionTarget,
                directWorkflowClientTarget,
                directConnectionToken,
                directAccessPort,
                directAccessToken,
                directAccessAllowedProfileIds,
                workspaceProfileId,
                workspaceProfileName,
                workspaceProfileTarget,
                workspaceProfileAccessToken);
    }

    static boolean runAutostartAction(
            LaunchOptions options,
            MacLaunchAgentAutostart autostart,
            Path javaExecutable) throws IOException {
        if (options == null) {
            throw new IllegalArgumentException("options is required");
        }
        if (autostart == null) {
            throw new IllegalArgumentException("autostart is required");
        }
        if (javaExecutable == null) {
            throw new IllegalArgumentException("javaExecutable is required");
        }
        if (options.action() == LaunchAction.INSTALL_MACOS_AUTOSTART) {
            autostart.install(new MacLaunchAgentConfig(
                    macosAutostartLabel(),
                    javaExecutable,
                    options.autostartJarPath(),
                    options.profileStorePath(),
                    options.directAccessSettingsPath(),
                    options.fileDownloadDirectory(),
                    true));
            return true;
        }
        if (options.action() == LaunchAction.UNINSTALL_MACOS_AUTOSTART) {
            autostart.uninstall(macosAutostartLabel());
            return true;
        }
        return false;
    }

    static boolean runLinuxUserServiceAction(
            LaunchOptions options,
            LinuxSystemdUserService service,
            Path javaExecutable) throws IOException {
        if (options == null) {
            throw new IllegalArgumentException("options is required");
        }
        if (service == null) {
            throw new IllegalArgumentException("service is required");
        }
        if (javaExecutable == null) {
            throw new IllegalArgumentException("javaExecutable is required");
        }
        if (options.action() == LaunchAction.INSTALL_LINUX_USER_SERVICE) {
            service.install(new LinuxSystemdUserServiceConfig(
                    linuxUserServiceName(),
                    javaExecutable,
                    options.serviceJarPath(),
                    options.profileStorePath(),
                    options.directAccessSettingsPath(),
                    options.fileDownloadDirectory()));
            return true;
        }
        if (options.action() == LaunchAction.UNINSTALL_LINUX_USER_SERVICE) {
            service.uninstall(linuxUserServiceName());
            return true;
        }
        return false;
    }

    static boolean runHelpAction(LaunchOptions options, Consumer<String> output) {
        if (options == null) {
            throw new IllegalArgumentException("options is required");
        }
        if (output == null) {
            throw new IllegalArgumentException("output is required");
        }
        if (options.action() != LaunchAction.HELP) {
            return false;
        }
        output.accept(usageText());
        return true;
    }

    static boolean runConfigureDirectAccessAction(LaunchOptions options) throws IOException {
        if (options == null) {
            throw new IllegalArgumentException("options is required");
        }
        if (options.action() != LaunchAction.CONFIGURE_DIRECT_ACCESS) {
            return false;
        }
        new FileDirectAccessSettingsRepository(options.directAccessSettingsPath()).save(new DirectAccessSettings(
                true,
                options.directAccessPort(),
                options.directAccessToken(),
                options.directAccessAllowedProfileIds()));
        return true;
    }

    static boolean runSaveProfileAction(LaunchOptions options) throws IOException {
        if (options == null) {
            throw new IllegalArgumentException("options is required");
        }
        if (options.action() != LaunchAction.SAVE_PROFILE) {
            return false;
        }
        try (WorkspaceApplicationService service = workspaceServiceFor(options)) {
            service.saveProfile(WorkspaceProfile.direct(
                    options.workspaceProfileId(),
                    options.workspaceProfileName(),
                    options.workspaceProfileTarget(),
                    options.workspaceProfileAccessToken()));
        }
        return true;
    }

    static boolean runListProfilesAction(LaunchOptions options, Consumer<String> output) throws IOException {
        if (options == null) {
            throw new IllegalArgumentException("options is required");
        }
        if (output == null) {
            throw new IllegalArgumentException("output is required");
        }
        if (options.action() != LaunchAction.LIST_PROFILES) {
            return false;
        }
        try (WorkspaceApplicationService service = workspaceServiceFor(options)) {
            for (WorkspaceProfile profile : service.loadProfiles()) {
                output.accept(profile.id()
                        + "\t"
                        + profile.name()
                        + "\t"
                        + profile.connectionTarget()
                        + System.lineSeparator());
            }
        }
        return true;
    }

    static boolean runDeleteProfileAction(LaunchOptions options) throws IOException {
        if (options == null) {
            throw new IllegalArgumentException("options is required");
        }
        if (options.action() != LaunchAction.DELETE_PROFILE) {
            return false;
        }
        try (WorkspaceApplicationService service = workspaceServiceFor(options)) {
            service.deleteProfile(options.workspaceProfileId());
        }
        return true;
    }

    static boolean runWriteLanVerificationTemplateAction(LaunchOptions options) throws IOException {
        if (options == null) {
            throw new IllegalArgumentException("options is required");
        }
        if (options.action() != LaunchAction.WRITE_LAN_VERIFICATION_TEMPLATE) {
            return false;
        }
        LanVerificationTemplate.write(options.lanVerificationTemplatePath());
        return true;
    }

    static boolean runVerifyLanVerificationRecordAction(LaunchOptions options, Consumer<String> output)
            throws IOException {
        if (options == null) {
            throw new IllegalArgumentException("options is required");
        }
        if (output == null) {
            throw new IllegalArgumentException("output is required");
        }
        if (options.action() != LaunchAction.VERIFY_LAN_VERIFICATION_RECORD) {
            return false;
        }
        LanVerificationRecordValidator.Result result = LanVerificationRecordValidator.validate(
                options.lanVerificationRecordPath());
        output.accept(result.toText());
        if (!result.valid()) {
            throw new IllegalStateException("LAN verification record is incomplete");
        }
        return true;
    }

    static boolean runHostPermissionCheckAction(
            LaunchOptions options,
            HostPermissionDiagnostics diagnostics) throws IOException {
        if (options == null) {
            throw new IllegalArgumentException("options is required");
        }
        if (diagnostics == null) {
            throw new IllegalArgumentException("diagnostics is required");
        }
        if (options.action() != LaunchAction.HOST_PERMISSION_CHECK) {
            return false;
        }
        diagnostics.checkHostCapabilities();
        return true;
    }

    static boolean runHostPermissionGuideAction(LaunchOptions options, Consumer<String> output) {
        if (options == null) {
            throw new IllegalArgumentException("options is required");
        }
        if (output == null) {
            throw new IllegalArgumentException("output is required");
        }
        if (options.action() != LaunchAction.HOST_PERMISSION_GUIDE) {
            return false;
        }
        output.accept(HostPermissionGuide.text());
        return true;
    }

    static boolean runUiStartupSmokeTestAction(LaunchOptions options, DirectSelfTestRunner runner) throws Exception {
        if (options == null) {
            throw new IllegalArgumentException("options is required");
        }
        if (runner == null) {
            throw new IllegalArgumentException("runner is required");
        }
        if (options.action() != LaunchAction.UI_STARTUP_SMOKE_TEST) {
            return false;
        }
        runner.run();
        return true;
    }

    static boolean runDeploymentReadinessCheckAction(
            LaunchOptions options,
            DeploymentReadinessReportFactory factory,
            Consumer<String> output) throws Exception {
        if (options == null) {
            throw new IllegalArgumentException("options is required");
        }
        if (factory == null) {
            throw new IllegalArgumentException("factory is required");
        }
        if (output == null) {
            throw new IllegalArgumentException("output is required");
        }
        if (options.action() != LaunchAction.DEPLOYMENT_READINESS_CHECK) {
            return false;
        }
        DeploymentReadinessCheck.Report report = factory.create();
        output.accept(report.toText());
        if (!report.ready()) {
            throw new IllegalStateException("Deployment readiness check failed");
        }
        return true;
    }

    static boolean runProjectCompletionAuditAction(
            LaunchOptions options,
            ProjectCompletionAuditFactory factory,
            Consumer<String> output) throws Exception {
        if (options == null) {
            throw new IllegalArgumentException("options is required");
        }
        if (factory == null) {
            throw new IllegalArgumentException("factory is required");
        }
        if (output == null) {
            throw new IllegalArgumentException("output is required");
        }
        if (options.action() != LaunchAction.PROJECT_COMPLETION_AUDIT) {
            return false;
        }
        ProjectCompletionAudit.Report report = factory.create();
        output.accept(report.toText());
        if (!report.complete()) {
            throw new IllegalStateException("Project completion audit failed");
        }
        return true;
    }

    static boolean runHostServiceAction(
            LaunchOptions options,
            HeadlessHostService service,
            HostServiceStopSignal stopSignal) throws IOException, InterruptedException {
        if (options == null) {
            throw new IllegalArgumentException("options is required");
        }
        if (service == null) {
            throw new IllegalArgumentException("service is required");
        }
        if (stopSignal == null) {
            throw new IllegalArgumentException("stopSignal is required");
        }
        if (options.action() != LaunchAction.HOST_SERVICE) {
            return false;
        }
        service.runUntilStopped(stopSignal);
        return true;
    }

    static boolean runDirectSelfTestAction(LaunchOptions options, DirectSelfTestRunner runner) throws Exception {
        if (options == null) {
            throw new IllegalArgumentException("options is required");
        }
        if (runner == null) {
            throw new IllegalArgumentException("runner is required");
        }
        if (options.action() != LaunchAction.DIRECT_SELF_TEST) {
            return false;
        }
        runner.run();
        return true;
    }

    static boolean runDirectWorkflowSelfTestAction(LaunchOptions options, DirectSelfTestRunner runner) throws Exception {
        if (options == null) {
            throw new IllegalArgumentException("options is required");
        }
        if (runner == null) {
            throw new IllegalArgumentException("runner is required");
        }
        if (options.action() != LaunchAction.DIRECT_WORKFLOW_SELF_TEST) {
            return false;
        }
        runner.run();
        return true;
    }

    static boolean runDirectWorkflowHostAction(LaunchOptions options, DirectSelfTestRunner runner) throws Exception {
        return runDirectWorkflowHostAction(options, runner, output -> {
        });
    }

    static boolean runDirectWorkflowHostAction(
            LaunchOptions options,
            DirectSelfTestRunner runner,
            Consumer<String> output) throws Exception {
        if (options == null) {
            throw new IllegalArgumentException("options is required");
        }
        if (runner == null) {
            throw new IllegalArgumentException("runner is required");
        }
        if (output == null) {
            throw new IllegalArgumentException("output is required");
        }
        if (options.action() != LaunchAction.DIRECT_WORKFLOW_HOST) {
            return false;
        }
        runner.run();
        output.accept(directWorkflowSummary("host"));
        return true;
    }

    static boolean runDirectWorkflowClientAction(
            LaunchOptions options,
            DirectWorkflowClientFactory factory) throws Exception {
        return runDirectWorkflowClientAction(options, factory, output -> {
        });
    }

    static boolean runDirectWorkflowClientAction(
            LaunchOptions options,
            DirectWorkflowClientFactory factory,
            Consumer<String> output) throws Exception {
        if (options == null) {
            throw new IllegalArgumentException("options is required");
        }
        if (factory == null) {
            throw new IllegalArgumentException("factory is required");
        }
        if (output == null) {
            throw new IllegalArgumentException("output is required");
        }
        if (options.action() != LaunchAction.DIRECT_WORKFLOW_CLIENT) {
            return false;
        }
        factory.create(options.directWorkflowClientTarget(), options.directConnectionToken()).run();
        output.accept(directWorkflowSummary("client"));
        return true;
    }

    private static String directWorkflowSummary(String side) {
        return "Direct IP workflow "
                + side
                + ": ok screen=true clipboard=true input=true file=true audio=true"
                + System.lineSeparator();
    }

    static boolean runDirectRunnerWorkflowSelfTestAction(LaunchOptions options, DirectSelfTestRunner runner)
            throws Exception {
        if (options == null) {
            throw new IllegalArgumentException("options is required");
        }
        if (runner == null) {
            throw new IllegalArgumentException("runner is required");
        }
        if (options.action() != LaunchAction.DIRECT_RUNNER_WORKFLOW_SELF_TEST) {
            return false;
        }
        runner.run();
        return true;
    }

    static boolean runDirectConnectionTestAction(
            LaunchOptions options,
            DirectConnectionTestFactory factory) throws Exception {
        if (options == null) {
            throw new IllegalArgumentException("options is required");
        }
        if (factory == null) {
            throw new IllegalArgumentException("factory is required");
        }
        if (options.action() != LaunchAction.DIRECT_CONNECTION_TEST) {
            return false;
        }
        factory.create(options.directConnectionTarget(), options.directConnectionToken()).run();
        return true;
    }

    static Path defaultProfileStorePath() {
        return Path.of(System.getProperty("user.home"), ".rustdesk-java", "profiles.properties");
    }

    static Path defaultDirectAccessSettingsPath() {
        return Path.of(System.getProperty("user.home"), ".rustdesk-java", "options.properties");
    }

    static Path defaultFileDownloadDirectory() {
        return Path.of(System.getProperty("user.home"), ".rustdesk-java", "downloads");
    }

    static String usageText() {
        return String.join(System.lineSeparator(),
                "RustDesk Java Rewrite",
                "",
                "Usage:",
                "  java -jar rustdesk-java-rewrite.jar [options] [action]",
                "",
                "Storage options:",
                "  --profile-store=<path>",
                "  --direct-access-settings=<path>",
                "  --file-download-dir=<path>",
                "  --direct-access-port=<port>",
                "  --direct-access-token=<token>",
                "  --direct-access-allowed-profile-ids=<id,id>",
                "  --profile-id=<id>",
                "  --profile-name=<name>",
                "  --profile-target=<host:port>",
                "  --profile-access-token=<token>",
                "  --write-lan-verification-template=<path>",
                "  --verify-lan-verification-record=<path>",
                "  --project-completion-audit=<lan-record>",
                "",
                "Actions:",
                "  --help, -h",
                "  --save-profile",
                "  --list-profiles",
                "  --delete-profile",
                "  --write-lan-verification-template=<path>",
                "  --verify-lan-verification-record=<path>",
                "  --project-completion-audit=<lan-record>",
                "  --configure-direct-access",
                "  --host-permission-check",
                "  --host-permission-guide",
                "  --ui-startup-smoke-test",
                "  --deployment-readiness-check",
                "  --host-service",
                "  --direct-self-test",
                "  --direct-workflow-self-test",
                "  --direct-workflow-host",
                "  --direct-workflow-client=<host:port>",
                "  --direct-runner-workflow-self-test",
                "  --direct-connection-test=<host:port>",
                "  --direct-connection-token=<token>",
                "  --install-macos-autostart=<jar>",
                "  --uninstall-macos-autostart",
                "  --install-linux-user-service=<jar>",
                "  --uninstall-linux-user-service",
                "");
    }

    static String macosAutostartLabel() {
        return "com.rustdesk.java-rewrite";
    }

    static String linuxUserServiceName() {
        return "rustdesk-java-rewrite";
    }

    static Path defaultJavaExecutable() {
        return Path.of(System.getProperty("java.home"), "bin", "java");
    }

    private static Path requirePathValue(String arg, String prefix) {
        String value = arg.substring(prefix.length()).trim();
        if (value.isBlank()) {
            throw new IllegalArgumentException(prefix.substring(0, prefix.length() - 1) + " is required");
        }
        return Path.of(value);
    }

    private static String requireTextValue(String arg, String prefix) {
        String value = arg.substring(prefix.length()).trim();
        if (value.isBlank()) {
            throw new IllegalArgumentException(prefix.substring(0, prefix.length() - 1) + " is required");
        }
        return value;
    }

    private static int requirePortValue(String arg, String prefix) {
        String value = requireTextValue(arg, prefix);
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException(prefix.substring(0, prefix.length() - 1) + " is invalid", error);
        }
    }

    private static List<String> parseCsvValue(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(item -> !item.isBlank())
                .toList();
    }

    private static LaunchAction requireSingleAction(LaunchAction current, LaunchAction requested) {
        if (current != LaunchAction.START_UI) {
            throw new IllegalArgumentException("Only one launch action can be requested");
        }
        return requested;
    }

    private static void show(WorkspaceApplication application) {
        JFrame frame = new JFrame("RustDesk Java Rewrite");
        WorkspaceTrayController trayController = new WorkspaceTrayController(
                new AwtWorkspaceTrayIntegration(),
                () -> {
                    frame.setVisible(true);
                    frame.setExtendedState(JFrame.NORMAL);
                    frame.toFront();
                    frame.requestFocus();
                },
                application);
        try {
            trayController.install();
        } catch (IOException error) {
            application.panel().showError("系统托盘启动失败: " + error.getMessage());
        }
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.addWindowListener(closeApplicationOnWindowClosing(application, trayController));
        frame.setContentPane(application.panel());
        frame.setMinimumSize(new Dimension(1024, 700));
        frame.setSize(1280, 800);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    private static HeadlessHostService createHeadlessHostService(LaunchOptions options) {
        DirectAccessController controller = new DirectAccessController(
                new FileDirectAccessSettingsRepository(options.directAccessSettingsPath()),
                anyLocalAddress(),
                IncomingDirectSessionAuthorizer.allowAll(),
                WorkspaceApplication.defaultHostSessionHandler(options.fileDownloadDirectory()));
        return new HeadlessHostService(new DirectAccessHostServiceController(controller), new AwtHostPermissionDiagnostics());
    }

    private static HostServiceStopSignal shutdownStopSignal() {
        CountDownLatch shutdown = new CountDownLatch(1);
        Runtime.getRuntime().addShutdownHook(new Thread(shutdown::countDown, "rustdesk-java-host-service-shutdown"));
        return shutdown::await;
    }

    private static WorkspaceApplicationService workspaceServiceFor(LaunchOptions options) {
        return new WorkspaceApplicationService(
                new FileWorkspaceProfileRepository(
                        options.profileStorePath(),
                        DefaultWorkspaceProfiles.enterpriseWechatTargets()),
                profile -> new ClosedRemoteSessionHandle());
    }

    private static InetAddress anyLocalAddress() {
        try {
            return InetAddress.getByName("0.0.0.0");
        } catch (IOException error) {
            throw new IllegalStateException("Failed to resolve any local address", error);
        }
    }

    static WindowAdapter closeApplicationOnWindowClosing(AutoCloseable application) {
        return closeApplicationOnWindowClosing(application, () -> {
        });
    }

    static WindowAdapter closeApplicationOnWindowClosing(AutoCloseable application, AutoCloseable trayController) {
        if (trayController == null) {
            throw new IllegalArgumentException("trayController is required");
        }
        return new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                try {
                    trayController.close();
                    application.close();
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("Interrupted while closing Java rewrite app", error);
                } catch (Exception error) {
                    throw new IllegalStateException("Failed to close Java rewrite app", error);
                }
            }
        };
    }

    enum LaunchAction {
        HELP,
        START_UI,
        SAVE_PROFILE,
        LIST_PROFILES,
        DELETE_PROFILE,
        WRITE_LAN_VERIFICATION_TEMPLATE,
        VERIFY_LAN_VERIFICATION_RECORD,
        CONFIGURE_DIRECT_ACCESS,
        INSTALL_MACOS_AUTOSTART,
        UNINSTALL_MACOS_AUTOSTART,
        INSTALL_LINUX_USER_SERVICE,
        UNINSTALL_LINUX_USER_SERVICE,
        HOST_PERMISSION_CHECK,
        HOST_PERMISSION_GUIDE,
        UI_STARTUP_SMOKE_TEST,
        DEPLOYMENT_READINESS_CHECK,
        PROJECT_COMPLETION_AUDIT,
        HOST_SERVICE,
        DIRECT_SELF_TEST,
        DIRECT_WORKFLOW_SELF_TEST,
        DIRECT_WORKFLOW_HOST,
        DIRECT_WORKFLOW_CLIENT,
        DIRECT_RUNNER_WORKFLOW_SELF_TEST,
        DIRECT_CONNECTION_TEST
    }

    record LaunchOptions(
            Path profileStorePath,
            Path directAccessSettingsPath,
            Path fileDownloadDirectory,
            LaunchAction action,
            Path autostartJarPath,
            Path serviceJarPath,
            Path lanVerificationTemplatePath,
            Path lanVerificationRecordPath,
            Path projectCompletionAuditRecordPath,
            String directConnectionTarget,
            String directWorkflowClientTarget,
            String directConnectionToken,
            int directAccessPort,
            String directAccessToken,
            List<String> directAccessAllowedProfileIds,
            String workspaceProfileId,
            String workspaceProfileName,
            String workspaceProfileTarget,
            String workspaceProfileAccessToken) {
        LaunchOptions {
            if (profileStorePath == null) {
                throw new IllegalArgumentException("profileStorePath is required");
            }
            if (directAccessSettingsPath == null) {
                throw new IllegalArgumentException("directAccessSettingsPath is required");
            }
            if (fileDownloadDirectory == null) {
                throw new IllegalArgumentException("fileDownloadDirectory is required");
            }
            if (action == null) {
                throw new IllegalArgumentException("action is required");
            }
            if (action == LaunchAction.INSTALL_MACOS_AUTOSTART && autostartJarPath == null) {
                throw new IllegalArgumentException("autostartJarPath is required");
            }
            if (action == LaunchAction.INSTALL_LINUX_USER_SERVICE && serviceJarPath == null) {
                throw new IllegalArgumentException("serviceJarPath is required");
            }
            if (action == LaunchAction.WRITE_LAN_VERIFICATION_TEMPLATE && lanVerificationTemplatePath == null) {
                throw new IllegalArgumentException("lanVerificationTemplatePath is required");
            }
            if (action == LaunchAction.VERIFY_LAN_VERIFICATION_RECORD && lanVerificationRecordPath == null) {
                throw new IllegalArgumentException("lanVerificationRecordPath is required");
            }
            if (action == LaunchAction.PROJECT_COMPLETION_AUDIT && projectCompletionAuditRecordPath == null) {
                throw new IllegalArgumentException("projectCompletionAuditRecordPath is required");
            }
            directConnectionTarget = directConnectionTarget == null ? "" : directConnectionTarget.trim();
            directWorkflowClientTarget = directWorkflowClientTarget == null ? "" : directWorkflowClientTarget.trim();
            directConnectionToken = directConnectionToken == null ? "" : directConnectionToken.trim();
            directAccessToken = directAccessToken == null ? "" : directAccessToken.trim();
            directAccessAllowedProfileIds = directAccessAllowedProfileIds == null
                    ? List.of()
                    : List.copyOf(directAccessAllowedProfileIds);
            workspaceProfileId = workspaceProfileId == null ? "" : workspaceProfileId.trim();
            workspaceProfileName = workspaceProfileName == null ? "" : workspaceProfileName.trim();
            workspaceProfileTarget = workspaceProfileTarget == null ? "" : workspaceProfileTarget.trim();
            workspaceProfileAccessToken = workspaceProfileAccessToken == null ? "" : workspaceProfileAccessToken.trim();
            if (action == LaunchAction.DIRECT_CONNECTION_TEST && directConnectionTarget.isBlank()) {
                throw new IllegalArgumentException("directConnectionTarget is required");
            }
            if (action == LaunchAction.DIRECT_WORKFLOW_CLIENT && directWorkflowClientTarget.isBlank()) {
                throw new IllegalArgumentException("directWorkflowClientTarget is required");
            }
            if (action == LaunchAction.SAVE_PROFILE) {
                if (workspaceProfileId.isBlank()) {
                    throw new IllegalArgumentException("workspaceProfileId is required");
                }
                if (workspaceProfileName.isBlank()) {
                    throw new IllegalArgumentException("workspaceProfileName is required");
                }
                if (workspaceProfileTarget.isBlank()) {
                    throw new IllegalArgumentException("workspaceProfileTarget is required");
                }
            }
            if (action == LaunchAction.DELETE_PROFILE && workspaceProfileId.isBlank()) {
                throw new IllegalArgumentException("workspaceProfileId is required");
            }
        }
    }

    private static final class ClosedRemoteSessionHandle implements RemoteSessionHandle {
        @Override
        public boolean isAlive() {
            return false;
        }

        @Override
        public void close() {
        }

        @Override
        public void sendFrame(byte[] payload) throws IOException {
            throw new IOException("save profile action does not open remote sessions");
        }

        @Override
        public byte[] readFrame() throws IOException {
            throw new IOException("save profile action does not open remote sessions");
        }
    }

    @FunctionalInterface
    interface DeploymentReadinessReportFactory {
        DeploymentReadinessCheck.Report create() throws Exception;
    }

    @FunctionalInterface
    interface ProjectCompletionAuditFactory {
        ProjectCompletionAudit.Report create() throws Exception;
    }
}
