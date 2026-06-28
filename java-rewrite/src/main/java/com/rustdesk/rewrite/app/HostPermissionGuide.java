package com.rustdesk.rewrite.app;

public final class HostPermissionGuide {
    private HostPermissionGuide() {
    }

    public static String text() {
        return String.join(System.lineSeparator(),
                "Host Permission Guide",
                "",
                "Run this before installing or starting a Direct IP host service:",
                "  java -jar rustdesk-java-rewrite.jar --host-permission-check",
                "",
                "macOS:",
                "  1. Open System Settings > Privacy & Security > Screen Recording.",
                "  2. Enable the Java runtime or packaged RustDesk Java app.",
                "  3. Open Privacy & Security > Accessibility.",
                "  4. Enable the same Java runtime or packaged app for remote input control.",
                "  5. If audio is required, allow microphone/audio input for the runtime or app.",
                "  6. Allow incoming connections through the firewall for the Direct IP port.",
                "",
                "Linux desktop:",
                "  1. Run the host service from an active graphical user session.",
                "  2. Confirm the desktop session allows screen capture for the Java process.",
                "  3. Confirm the session allows input injection for remote mouse and keyboard events.",
                "  4. Confirm clipboard and audio devices are available to the user service.",
                "  5. Open the Direct IP port in the host firewall if one is enabled.",
                "",
                "General checks:",
                "  1. Do not start real host sessions with -Djava.awt.headless=true.",
                "  2. Keep profile and Direct IP settings files in a user-private directory.",
                "  3. Run --deployment-readiness-check before the two-machine LAN test.",
                "  4. Record permission decisions in the LAN verification record.",
                "");
    }
}
