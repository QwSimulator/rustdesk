package com.rustdesk.rewrite.platform;

import com.rustdesk.rewrite.net.TestSupport;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class LinuxSystemdUserServiceTest {
    public static void main(String[] args) throws IOException {
        installWritesSystemdUserServiceUnit();
        installEscapesExecStartArguments();
        uninstallRemovesSystemdUserServiceUnit();
    }

    private static void installWritesSystemdUserServiceUnit() throws IOException {
        Path dir = Files.createTempDirectory("rustdesk-java-systemd-user");
        LinuxSystemdUserService service = new LinuxSystemdUserService(dir);
        LinuxSystemdUserServiceConfig config = new LinuxSystemdUserServiceConfig(
                "rustdesk-java-rewrite",
                Path.of("/usr/bin/java"),
                Path.of("/opt/RustDesk Java/rustdesk-java-rewrite.jar"),
                Path.of("/home/test/.rustdesk-java/profiles.properties"),
                Path.of("/home/test/.rustdesk-java/options.properties"),
                Path.of("/home/test/Downloads/RustDesk Java"));

        Path unit = service.install(config);

        TestSupport.assertEquals(dir.resolve("rustdesk-java-rewrite.service"), unit, "unit path");
        String content = Files.readString(unit);
        TestSupport.assertTrue(content.contains("[Unit]"), "unit section");
        TestSupport.assertTrue(content.contains("Description=RustDesk Java Rewrite host service"), "description");
        TestSupport.assertTrue(content.contains("[Service]"), "service section");
        TestSupport.assertTrue(content.contains("Type=simple"), "service type");
        TestSupport.assertTrue(content.contains("ExecStart="), "exec start");
        TestSupport.assertTrue(content.contains("'--host-service'"), "host service argument");
        TestSupport.assertTrue(content.contains("[Install]"), "install section");
        TestSupport.assertTrue(content.contains("WantedBy=default.target"), "wanted by");
        TestSupport.assertTrue(service.isInstalled("rustdesk-java-rewrite"), "installed status");
    }

    private static void installEscapesExecStartArguments() throws IOException {
        Path dir = Files.createTempDirectory("rustdesk-java-systemd-user");
        LinuxSystemdUserService service = new LinuxSystemdUserService(dir);
        LinuxSystemdUserServiceConfig config = new LinuxSystemdUserServiceConfig(
                "rustdesk-java-rewrite",
                Path.of("/usr/bin/java"),
                Path.of("/opt/RustDesk Java/rewrite's.jar"),
                Path.of("/tmp/profiles.properties"),
                Path.of("/tmp/options.properties"),
                Path.of("/tmp/downloads with spaces"));

        Path unit = service.install(config);
        String content = Files.readString(unit);

        TestSupport.assertTrue(content.contains("'/opt/RustDesk Java/rewrite'\\''s.jar'"), "escaped single quote");
        TestSupport.assertTrue(content.contains("'--file-download-dir=/tmp/downloads with spaces'"), "escaped spaces");
    }

    private static void uninstallRemovesSystemdUserServiceUnit() throws IOException {
        Path dir = Files.createTempDirectory("rustdesk-java-systemd-user");
        LinuxSystemdUserService service = new LinuxSystemdUserService(dir);
        LinuxSystemdUserServiceConfig config = new LinuxSystemdUserServiceConfig(
                "rustdesk-java-rewrite",
                Path.of("/usr/bin/java"),
                Path.of("/tmp/rewrite.jar"),
                Path.of("/tmp/profiles.properties"),
                Path.of("/tmp/options.properties"),
                Path.of("/tmp/downloads"));

        service.install(config);
        service.uninstall("rustdesk-java-rewrite");

        TestSupport.assertFalse(service.isInstalled("rustdesk-java-rewrite"), "uninstalled status");
    }
}
