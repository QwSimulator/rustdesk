package com.rustdesk.rewrite.platform;

import com.rustdesk.rewrite.net.TestSupport;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class MacLaunchAgentAutostartTest {
    public static void main(String[] args) throws IOException {
        installWritesLaunchAgentPlist();
        installEscapesXmlValues();
        uninstallRemovesLaunchAgentPlist();
    }

    private static void installWritesLaunchAgentPlist() throws IOException {
        Path dir = Files.createTempDirectory("rustdesk-java-launchagents");
        MacLaunchAgentAutostart autostart = new MacLaunchAgentAutostart(dir);
        MacLaunchAgentConfig config = new MacLaunchAgentConfig(
                "com.rustdesk.java-rewrite",
                Path.of("/Library/Java/JavaVirtualMachines/openjdk-26.jdk/Contents/Home/bin/java"),
                Path.of("/Applications/RustDesk Java/rustdesk-java-rewrite.jar"),
                Path.of("/Users/test/.rustdesk-java/profiles.properties"),
                Path.of("/Users/test/.rustdesk-java/options.properties"),
                Path.of("/Users/test/Downloads/RustDesk Java"));

        Path plist = autostart.install(config);

        TestSupport.assertEquals(dir.resolve("com.rustdesk.java-rewrite.plist"), plist, "plist path");
        String content = Files.readString(plist);
        TestSupport.assertTrue(content.contains("<key>Label</key>"), "label key");
        TestSupport.assertTrue(content.contains("<string>com.rustdesk.java-rewrite</string>"), "label value");
        TestSupport.assertTrue(content.contains("<string>-jar</string>"), "jar argument");
        TestSupport.assertTrue(
                content.contains("<string>/Applications/RustDesk Java/rustdesk-java-rewrite.jar</string>"),
                "app jar argument");
        TestSupport.assertTrue(
                content.contains("<string>--profile-store=/Users/test/.rustdesk-java/profiles.properties</string>"),
                "profile store argument");
        TestSupport.assertTrue(content.contains("<key>RunAtLoad</key>"), "run at load key");
        TestSupport.assertTrue(autostart.isInstalled("com.rustdesk.java-rewrite"), "installed status");
    }

    private static void installEscapesXmlValues() throws IOException {
        Path dir = Files.createTempDirectory("rustdesk-java-launchagents");
        MacLaunchAgentAutostart autostart = new MacLaunchAgentAutostart(dir);
        MacLaunchAgentConfig config = new MacLaunchAgentConfig(
                "com.rustdesk.java-rewrite",
                Path.of("/tmp/java"),
                Path.of("/tmp/RustDesk & Java/rewrite.jar"),
                Path.of("/tmp/profiles.properties"),
                Path.of("/tmp/options.properties"),
                Path.of("/tmp/downloads<incoming>"));

        Path plist = autostart.install(config);
        String content = Files.readString(plist);

        TestSupport.assertTrue(content.contains("/tmp/RustDesk &amp; Java/rewrite.jar"), "escaped ampersand");
        TestSupport.assertTrue(content.contains("--file-download-dir=/tmp/downloads&lt;incoming&gt;"), "escaped angle brackets");
    }

    private static void uninstallRemovesLaunchAgentPlist() throws IOException {
        Path dir = Files.createTempDirectory("rustdesk-java-launchagents");
        MacLaunchAgentAutostart autostart = new MacLaunchAgentAutostart(dir);
        MacLaunchAgentConfig config = new MacLaunchAgentConfig(
                "com.rustdesk.java-rewrite",
                Path.of("/tmp/java"),
                Path.of("/tmp/rewrite.jar"),
                Path.of("/tmp/profiles.properties"),
                Path.of("/tmp/options.properties"),
                Path.of("/tmp/downloads"));

        autostart.install(config);
        autostart.uninstall("com.rustdesk.java-rewrite");

        TestSupport.assertFalse(autostart.isInstalled("com.rustdesk.java-rewrite"), "uninstalled status");
    }
}
