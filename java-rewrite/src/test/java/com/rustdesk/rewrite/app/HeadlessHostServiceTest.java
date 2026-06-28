package com.rustdesk.rewrite.app;

import com.rustdesk.rewrite.net.TestSupport;

import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public final class HeadlessHostServiceTest {
    public static void main(String[] args) throws Exception {
        runStartsControllerWaitsForStopSignalAndClosesController();
        disabledDirectAccessFailsAndClosesController();
        permissionDiagnosticsFailurePreventsListenerStart();
        directAccessControllerAdapterDelegatesLifecycle();
    }

    private static void runStartsControllerWaitsForStopSignalAndClosesController() throws Exception {
        RecordingHostServiceController controller = new RecordingHostServiceController(true, 22000);
        RecordingStopSignal stopSignal = new RecordingStopSignal();
        HeadlessHostService service = new HeadlessHostService(controller);
        Thread thread = new Thread(() -> {
            try {
                service.runUntilStopped(stopSignal);
            } catch (IOException | InterruptedException error) {
                throw new IllegalStateException(error);
            }
        });

        thread.start();
        TestSupport.assertTrue(controller.startedLatch.await(1, TimeUnit.SECONDS), "controller started");
        TestSupport.assertFalse(controller.closed, "controller still open before stop signal");

        stopSignal.stop();
        thread.join(1_000);

        TestSupport.assertFalse(thread.isAlive(), "service thread stopped");
        TestSupport.assertTrue(controller.started, "controller start called");
        TestSupport.assertTrue(controller.closed, "controller closed after stop signal");
    }

    private static void disabledDirectAccessFailsAndClosesController() {
        RecordingHostServiceController controller = new RecordingHostServiceController(false, 0);
        HeadlessHostService service = new HeadlessHostService(controller);

        TestSupport.assertThrows(
                IOException.class,
                () -> service.runUntilStopped(new RecordingStopSignal()),
                "disabled direct access");
        TestSupport.assertTrue(controller.started, "controller start attempted");
        TestSupport.assertTrue(controller.closed, "controller closed after disabled direct access");
    }

    private static void permissionDiagnosticsFailurePreventsListenerStart() {
        RecordingHostServiceController controller = new RecordingHostServiceController(true, 22000);
        HeadlessHostService service = new HeadlessHostService(
                controller,
                () -> {
                    throw new IOException("Screen Recording permission is missing");
                });

        IOException error = null;
        try {
            service.runUntilStopped(new RecordingStopSignal());
        } catch (IOException thrown) {
            error = thrown;
        } catch (InterruptedException thrown) {
            Thread.currentThread().interrupt();
            throw new AssertionError("unexpected interruption", thrown);
        }

        TestSupport.assertTrue(error != null, "permission diagnostics error");
        TestSupport.assertTrue(
                error.getMessage().contains("Screen Recording permission is missing"),
                "permission diagnostics message");
        TestSupport.assertFalse(controller.started, "controller not started after permission failure");
        TestSupport.assertFalse(controller.closed, "controller not closed when never started");
    }

    private static void directAccessControllerAdapterDelegatesLifecycle() throws Exception {
        RecordingDirectAccessController controller = new RecordingDirectAccessController(true, 22000);
        DirectAccessHostServiceController adapter = new DirectAccessHostServiceController(controller);

        adapter.start();

        TestSupport.assertTrue(controller.applied, "direct access settings applied");
        TestSupport.assertTrue(adapter.isRunning(), "adapter running");
        TestSupport.assertEquals(22000, adapter.port(), "adapter port");

        adapter.close();

        TestSupport.assertTrue(controller.closed, "direct access controller closed");
    }

    private static final class RecordingHostServiceController implements HostServiceController {
        private final boolean running;
        private final int port;
        private final CountDownLatch startedLatch = new CountDownLatch(1);
        private boolean started;
        private boolean closed;

        private RecordingHostServiceController(boolean running, int port) {
            this.running = running;
            this.port = port;
        }

        @Override
        public void start() {
            started = true;
            startedLatch.countDown();
        }

        @Override
        public boolean isRunning() {
            return running;
        }

        @Override
        public int port() {
            return port;
        }

        @Override
        public void close() {
            closed = true;
        }
    }

    private static final class RecordingStopSignal implements HostServiceStopSignal {
        private final CountDownLatch stopLatch = new CountDownLatch(1);

        @Override
        public void awaitStop() throws InterruptedException {
            stopLatch.await();
        }

        private void stop() {
            stopLatch.countDown();
        }
    }

    private static final class RecordingDirectAccessController implements DirectAccessHostServiceController.DirectAccessControllerAdapter {
        private final boolean running;
        private final int port;
        private boolean applied;
        private boolean closed;

        private RecordingDirectAccessController(boolean running, int port) {
            this.running = running;
            this.port = port;
        }

        @Override
        public void applySettings() {
            applied = true;
        }

        @Override
        public boolean isRunning() {
            return running;
        }

        @Override
        public int port() {
            return port;
        }

        @Override
        public void close() {
            closed = true;
        }
    }
}
