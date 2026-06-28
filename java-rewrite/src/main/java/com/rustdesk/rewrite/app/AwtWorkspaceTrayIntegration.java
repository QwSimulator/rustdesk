package com.rustdesk.rewrite.app;

import java.awt.AWTException;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.MenuItem;
import java.awt.PopupMenu;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.awt.image.BufferedImage;
import java.io.IOException;

public final class AwtWorkspaceTrayIntegration implements WorkspaceTrayIntegration {
    private final SystemTray systemTray;
    private TrayIcon trayIcon;

    public AwtWorkspaceTrayIntegration() {
        this(SystemTray.isSupported() ? SystemTray.getSystemTray() : null);
    }

    AwtWorkspaceTrayIntegration(SystemTray systemTray) {
        this.systemTray = systemTray;
    }

    @Override
    public boolean isSupported() {
        return systemTray != null;
    }

    @Override
    public void install(WorkspaceTrayMenu menu) throws IOException {
        if (!isSupported()) {
            return;
        }
        remove();
        PopupMenu popupMenu = new PopupMenu();
        MenuItem showItem = new MenuItem("Show RustDesk");
        showItem.addActionListener(event -> menu.showWindow().run());
        MenuItem exitItem = new MenuItem("Exit");
        exitItem.addActionListener(event -> menu.exitApplication().run());
        popupMenu.add(showItem);
        popupMenu.addSeparator();
        popupMenu.add(exitItem);

        TrayIcon icon = new TrayIcon(createIcon(), menu.tooltip(), popupMenu);
        icon.setImageAutoSize(true);
        icon.addActionListener(event -> menu.showWindow().run());
        try {
            systemTray.add(icon);
        } catch (AWTException error) {
            throw new IOException("Failed to install system tray icon", error);
        }
        trayIcon = icon;
    }

    @Override
    public void remove() {
        if (systemTray != null && trayIcon != null) {
            systemTray.remove(trayIcon);
            trayIcon = null;
        }
    }

    private static Image createIcon() {
        int size = 16;
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(new Color(28, 96, 220));
            graphics.fillRoundRect(1, 1, 14, 14, 4, 4);
            graphics.setColor(Color.WHITE);
            graphics.fillRect(4, 4, 8, 5);
            graphics.fillRect(6, 10, 4, 2);
        } finally {
            graphics.dispose();
        }
        return image;
    }
}
