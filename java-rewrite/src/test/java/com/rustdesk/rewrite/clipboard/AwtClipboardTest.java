package com.rustdesk.rewrite.clipboard;

import com.rustdesk.rewrite.net.TestSupport;

import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.io.IOException;

public final class AwtClipboardTest {
    public static void main(String[] args) throws Exception {
        writesTextToClipboard();
        readsTextFromClipboard();
    }

    private static void writesTextToClipboard() throws Exception {
        Clipboard clipboard = new Clipboard("test-clipboard");
        AwtClipboard awtClipboard = new AwtClipboard(clipboard);

        awtClipboard.setText("hello clipboard");

        TestSupport.assertEquals(
                "hello clipboard",
                clipboard.getData(DataFlavor.stringFlavor),
                "clipboard text");
    }

    private static void readsTextFromClipboard() throws Exception {
        Clipboard clipboard = new Clipboard("test-clipboard");
        clipboard.setContents(new java.awt.datatransfer.StringSelection("read clipboard"), null);
        AwtClipboard awtClipboard = new AwtClipboard(clipboard);

        TestSupport.assertEquals("read clipboard", awtClipboard.text().orElseThrow(), "clipboard text");
    }
}
