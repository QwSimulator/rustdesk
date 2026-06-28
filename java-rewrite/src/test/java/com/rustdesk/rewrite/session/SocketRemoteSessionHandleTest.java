package com.rustdesk.rewrite.session;

import com.rustdesk.rewrite.net.TestSupport;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public final class SocketRemoteSessionHandleTest {
    public static void main(String[] args) throws Exception {
        serializesConcurrentFrameWrites();
    }

    private static void serializesConcurrentFrameWrites() throws Exception {
        BlockingOutputStream output = new BlockingOutputStream();
        SocketRemoteSessionHandle handle = new SocketRemoteSessionHandle(new RecordingSocket(output));
        Thread first = new Thread(() -> sendUnchecked(handle, new byte[] {1, 1, 1}), "socket-send-first");
        Thread second = new Thread(() -> sendUnchecked(handle, new byte[] {2, 2, 2}), "socket-send-second");

        first.start();
        TestSupport.assertTrue(output.awaitFirstFrameBlocked(), "first frame write is blocked");
        second.start();
        first.join(1_000);
        second.join(1_000);

        TestSupport.assertFalse(first.isAlive(), "first sender finished");
        TestSupport.assertFalse(second.isAlive(), "second sender finished");
        TestSupport.assertFalse(
                output.secondWriterEnteredWhileFirstFrameBlocked(),
                "second frame write waits for first frame");
    }

    private static void sendUnchecked(RemoteSessionHandle handle, byte[] payload) {
        try {
            handle.sendFrame(payload);
        } catch (IOException error) {
            throw new IllegalStateException("send failed", error);
        }
    }

    private static final class RecordingSocket extends Socket {
        private final OutputStream output;
        private boolean closed;

        private RecordingSocket(OutputStream output) {
            this.output = output;
        }

        @Override
        public boolean isConnected() {
            return true;
        }

        @Override
        public synchronized boolean isClosed() {
            return closed;
        }

        @Override
        public synchronized void close() {
            closed = true;
        }

        @Override
        public OutputStream getOutputStream() {
            return output;
        }

        @Override
        public InputStream getInputStream() {
            return InputStream.nullInputStream();
        }
    }

    private static final class BlockingOutputStream extends OutputStream {
        private final CountDownLatch firstFrameBlocked = new CountDownLatch(1);
        private volatile boolean firstFrameReleased;
        private volatile boolean secondWriterEnteredWhileFirstFrameBlocked;
        private boolean firstWriteSeen;

        @Override
        public synchronized void write(int value) throws IOException {
            if ("socket-send-first".equals(Thread.currentThread().getName()) && !firstWriteSeen) {
                firstWriteSeen = true;
                firstFrameBlocked.countDown();
                waitForSecondWriterAttempt();
                firstFrameReleased = true;
                notifyAll();
                return;
            }
            if ("socket-send-second".equals(Thread.currentThread().getName()) && firstWriteSeen && !firstFrameReleased) {
                secondWriterEnteredWhileFirstFrameBlocked = true;
                notifyAll();
            }
        }

        private void waitForSecondWriterAttempt() throws IOException {
            long deadline = System.currentTimeMillis() + 200;
            while (!secondWriterEnteredWhileFirstFrameBlocked && System.currentTimeMillis() < deadline) {
                try {
                    wait(10);
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    throw new IOException("interrupted while coordinating writes", error);
                }
            }
        }

        private boolean awaitFirstFrameBlocked() throws InterruptedException {
            return firstFrameBlocked.await(1, TimeUnit.SECONDS);
        }

        private boolean secondWriterEnteredWhileFirstFrameBlocked() {
            return secondWriterEnteredWhileFirstFrameBlocked;
        }
    }
}
