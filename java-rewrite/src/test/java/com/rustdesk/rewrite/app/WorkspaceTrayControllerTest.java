package com.rustdesk.rewrite.app;

import com.rustdesk.rewrite.net.TestSupport;

public final class WorkspaceTrayControllerTest {
    public static void main(String[] args) throws Exception {
        unsupportedTrayDoesNotInstall();
        installRegistersShowAndExitActions();
        closeRemovesInstalledTray();
    }

    private static void unsupportedTrayDoesNotInstall() throws Exception {
        RecordingTrayIntegration tray = new RecordingTrayIntegration(false);
        RecordingCloseable application = new RecordingCloseable();
        WorkspaceTrayController controller = new WorkspaceTrayController(tray, () -> {
        }, application);

        TestSupport.assertFalse(controller.install(), "unsupported tray skipped");
        TestSupport.assertEquals(0, tray.installCount, "unsupported tray install count");
        controller.close();
        TestSupport.assertEquals(0, tray.removeCount, "unsupported tray remove count");
    }

    private static void installRegistersShowAndExitActions() throws Exception {
        RecordingTrayIntegration tray = new RecordingTrayIntegration(true);
        RecordingBoolean windowVisible = new RecordingBoolean();
        RecordingCloseable application = new RecordingCloseable();
        WorkspaceTrayController controller = new WorkspaceTrayController(tray, windowVisible::setTrue, application);

        TestSupport.assertTrue(controller.install(), "supported tray installed");
        TestSupport.assertEquals("RustDesk Java Rewrite", tray.menu.tooltip(), "tray tooltip");

        tray.menu.showWindow().run();
        TestSupport.assertTrue(windowVisible.value, "tray show action displays window");

        tray.menu.exitApplication().run();
        TestSupport.assertTrue(application.closed, "tray exit action closes app");
        TestSupport.assertEquals(1, tray.removeCount, "tray exit action removes tray icon");
    }

    private static void closeRemovesInstalledTray() throws Exception {
        RecordingTrayIntegration tray = new RecordingTrayIntegration(true);
        WorkspaceTrayController controller = new WorkspaceTrayController(tray, () -> {
        }, new RecordingCloseable());

        controller.install();
        controller.close();
        controller.close();

        TestSupport.assertEquals(1, tray.removeCount, "tray removed once");
    }

    private static final class RecordingTrayIntegration implements WorkspaceTrayIntegration {
        private final boolean supported;
        private WorkspaceTrayMenu menu;
        private int installCount;
        private int removeCount;

        private RecordingTrayIntegration(boolean supported) {
            this.supported = supported;
        }

        @Override
        public boolean isSupported() {
            return supported;
        }

        @Override
        public void install(WorkspaceTrayMenu menu) {
            this.menu = menu;
            installCount++;
        }

        @Override
        public void remove() {
            removeCount++;
        }
    }

    private static final class RecordingCloseable implements AutoCloseable {
        private boolean closed;

        @Override
        public void close() {
            closed = true;
        }
    }

    private static final class RecordingBoolean {
        private boolean value;

        private void setTrue() {
            value = true;
        }
    }
}
