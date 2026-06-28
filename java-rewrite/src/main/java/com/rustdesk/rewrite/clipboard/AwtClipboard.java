package com.rustdesk.rewrite.clipboard;

import java.awt.GraphicsEnvironment;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.io.IOException;
import java.util.Optional;

public final class AwtClipboard implements LocalClipboard, LocalClipboardTextSource {
    private final Clipboard clipboard;

    public AwtClipboard(Clipboard clipboard) {
        if (clipboard == null) {
            throw new IllegalArgumentException("clipboard is required");
        }
        this.clipboard = clipboard;
    }

    public static AwtClipboard systemClipboard() {
        if (GraphicsEnvironment.isHeadless()) {
            throw new IllegalStateException("system clipboard is unavailable in headless mode");
        }
        return new AwtClipboard(Toolkit.getDefaultToolkit().getSystemClipboard());
    }

    @Override
    public void setText(String text) {
        if (text == null) {
            throw new IllegalArgumentException("text is required");
        }
        clipboard.setContents(new StringSelection(text), null);
    }

    @Override
    public Optional<String> text() throws IOException {
        if (!clipboard.isDataFlavorAvailable(DataFlavor.stringFlavor)) {
            return Optional.empty();
        }
        try {
            return Optional.of((String) clipboard.getData(DataFlavor.stringFlavor));
        } catch (UnsupportedFlavorException error) {
            return Optional.empty();
        }
    }
}
