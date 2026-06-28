package com.rustdesk.rewrite.ui;

import com.rustdesk.rewrite.protocol.DirectSessionClientHello;
import com.rustdesk.rewrite.server.IncomingDirectSessionAuthorizer;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.util.concurrent.atomic.AtomicBoolean;

public final class SwingIncomingDirectSessionAuthorizer implements IncomingDirectSessionAuthorizer {
    private final Confirmation confirmation;

    public SwingIncomingDirectSessionAuthorizer(Component parent) {
        this((title, message) -> confirmOnEventDispatchThread(parent, title, message));
    }

    SwingIncomingDirectSessionAuthorizer(Confirmation confirmation) {
        if (confirmation == null) {
            throw new IllegalArgumentException("confirmation is required");
        }
        this.confirmation = confirmation;
    }

    @Override
    public boolean authorize(DirectSessionClientHello clientHello) throws IOException {
        if (clientHello == null) {
            throw new IllegalArgumentException("clientHello is required");
        }
        return confirmation.confirm(
                "允许 Direct IP 连接",
                "远程设备请求连接:\n"
                        + "名称: " + clientHello.profileName() + "\n"
                        + "目标: " + clientHello.target() + "\n\n"
                        + "是否允许本次远程控制会话？");
    }

    private static boolean confirmOnEventDispatchThread(Component parent, String title, String message) throws IOException {
        if (SwingUtilities.isEventDispatchThread()) {
            return showDialog(parent, title, message);
        }
        AtomicBoolean decision = new AtomicBoolean(false);
        try {
            SwingUtilities.invokeAndWait(() -> decision.set(showDialog(parent, title, message)));
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while waiting for Direct IP authorization", error);
        } catch (InvocationTargetException error) {
            throw new IOException("Failed to show Direct IP authorization prompt", error.getCause());
        }
        return decision.get();
    }

    private static boolean showDialog(Component parent, String title, String message) {
        return JOptionPane.showConfirmDialog(
                parent,
                message,
                title,
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
    }

    @FunctionalInterface
    interface Confirmation {
        boolean confirm(String title, String message) throws IOException;
    }
}
