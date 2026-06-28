package com.rustdesk.rewrite.app;

import com.rustdesk.rewrite.net.TestSupport;

import java.nio.file.Files;
import java.nio.file.Path;

public final class UiStartupSmokeTestTest {
    public static void main(String[] args) throws Exception {
        startupSmokeTestInitializesApplicationWithoutShowingAWindow();
    }

    private static void startupSmokeTestInitializesApplicationWithoutShowingAWindow() throws Exception {
        Path directory = Files.createTempDirectory("rustdesk-java-ui-startup-smoke");
        UiStartupSmokeTest.Result result = new UiStartupSmokeTest(
                directory.resolve("profiles.properties"),
                directory.resolve("options.properties"),
                directory.resolve("downloads"))
                .runStartupSmokeTest();

        TestSupport.assertEquals(2, result.profileCount(), "default profiles loaded");
        TestSupport.assertFalse(result.directAccessRunning(), "direct access remains disabled by default");
        TestSupport.assertEquals(0, result.incomingDirectSessionCount(), "no incoming direct sessions");
    }
}
