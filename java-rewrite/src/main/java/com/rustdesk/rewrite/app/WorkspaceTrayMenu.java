package com.rustdesk.rewrite.app;

public record WorkspaceTrayMenu(String tooltip, Runnable showWindow, Runnable exitApplication) {
    public WorkspaceTrayMenu {
        if (tooltip == null || tooltip.isBlank()) {
            throw new IllegalArgumentException("tooltip is required");
        }
        if (showWindow == null) {
            throw new IllegalArgumentException("showWindow is required");
        }
        if (exitApplication == null) {
            throw new IllegalArgumentException("exitApplication is required");
        }
    }
}
