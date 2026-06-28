package com.rustdesk.rewrite.app;

import com.rustdesk.rewrite.server.DirectAccessController;

import java.io.IOException;

public final class DirectAccessHostServiceController implements HostServiceController {
    private final DirectAccessControllerAdapter controller;

    public DirectAccessHostServiceController(DirectAccessController controller) {
        this(new RealDirectAccessControllerAdapter(controller));
    }

    DirectAccessHostServiceController(DirectAccessControllerAdapter controller) {
        if (controller == null) {
            throw new IllegalArgumentException("controller is required");
        }
        this.controller = controller;
    }

    @Override
    public void start() throws IOException, InterruptedException {
        controller.applySettings();
    }

    @Override
    public boolean isRunning() {
        return controller.isRunning();
    }

    @Override
    public int port() {
        return controller.port();
    }

    @Override
    public void close() throws IOException, InterruptedException {
        controller.close();
    }

    interface DirectAccessControllerAdapter {
        void applySettings() throws IOException, InterruptedException;

        boolean isRunning();

        int port();

        void close() throws IOException, InterruptedException;
    }

    private static final class RealDirectAccessControllerAdapter implements DirectAccessControllerAdapter {
        private final DirectAccessController controller;

        private RealDirectAccessControllerAdapter(DirectAccessController controller) {
            if (controller == null) {
                throw new IllegalArgumentException("controller is required");
            }
            this.controller = controller;
        }

        @Override
        public void applySettings() throws IOException, InterruptedException {
            controller.applySettings();
        }

        @Override
        public boolean isRunning() {
            return controller.isRunning();
        }

        @Override
        public int port() {
            return controller.port();
        }

        @Override
        public void close() throws IOException, InterruptedException {
            controller.close();
        }
    }
}
