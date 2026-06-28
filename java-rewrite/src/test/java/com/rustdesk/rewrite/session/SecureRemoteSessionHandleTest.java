package com.rustdesk.rewrite.session;

import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.protocol.DirectSessionClientHello;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Queue;

public final class SecureRemoteSessionHandleTest {
    public static void main(String[] args) throws Exception {
        encryptsOutboundFramesAndDecryptsInboundFrames();
        rejectsFramesEncryptedWithDifferentAccessToken();
        rejectsFramesEncryptedForDifferentHandshakeContext();
        emptyAccessTokenLeavesHandleUnwrapped();
    }

    private static void encryptsOutboundFramesAndDecryptsInboundFrames() throws IOException {
        RecordingHandle clientWire = new RecordingHandle();
        RecordingHandle serverWire = new RecordingHandle();
        RemoteSessionHandle client = SecureRemoteSessionHandle.wrap(clientWire, "secret-code");
        RemoteSessionHandle server = SecureRemoteSessionHandle.wrap(serverWire, "secret-code");

        client.sendFrame(new byte[] {1, 2, 3, 4});
        serverWire.incoming.add(clientWire.sentFrame);

        TestSupport.assertFalse(Arrays.equals(new byte[] {1, 2, 3, 4}, clientWire.sentFrame), "wire frame is encrypted");
        TestSupport.assertBytesEquals(new byte[] {1, 2, 3, 4}, server.readFrame(), "decrypted frame");
    }

    private static void rejectsFramesEncryptedWithDifferentAccessToken() throws IOException {
        RecordingHandle senderWire = new RecordingHandle();
        RecordingHandle receiverWire = new RecordingHandle();
        RemoteSessionHandle sender = SecureRemoteSessionHandle.wrap(senderWire, "secret-code");
        RemoteSessionHandle receiver = SecureRemoteSessionHandle.wrap(receiverWire, "wrong-code");

        sender.sendFrame(new byte[] {9, 8, 7});
        receiverWire.incoming.add(senderWire.sentFrame);

        TestSupport.assertThrows(IOException.class, receiver::readFrame, "wrong access token");
    }

    private static void rejectsFramesEncryptedForDifferentHandshakeContext() throws IOException {
        RecordingHandle senderWire = new RecordingHandle();
        RecordingHandle receiverWire = new RecordingHandle();
        DirectSessionClientHello senderHello = new DirectSessionClientHello(
                "desk-a",
                "Desk A",
                "127.0.0.1:21118",
                "",
                "nonce-a",
                "proof-a");
        DirectSessionClientHello receiverHello = new DirectSessionClientHello(
                "desk-a",
                "Desk A",
                "127.0.0.1:21118",
                "",
                "nonce-b",
                "proof-b");
        RemoteSessionHandle sender = SecureRemoteSessionHandle.wrap(senderWire, "secret-code", senderHello);
        RemoteSessionHandle receiver = SecureRemoteSessionHandle.wrap(receiverWire, "secret-code", receiverHello);

        sender.sendFrame(new byte[] {4, 5, 6});
        receiverWire.incoming.add(senderWire.sentFrame);

        TestSupport.assertThrows(IOException.class, receiver::readFrame, "wrong handshake context");
    }

    private static void emptyAccessTokenLeavesHandleUnwrapped() {
        RecordingHandle wire = new RecordingHandle();

        RemoteSessionHandle handle = SecureRemoteSessionHandle.wrap(wire, " ");

        TestSupport.assertSame(wire, handle, "blank access token");
    }

    private static final class RecordingHandle implements RemoteSessionHandle {
        private final Queue<byte[]> incoming = new ArrayDeque<>();
        private byte[] sentFrame;
        private boolean alive = true;

        @Override
        public boolean isAlive() {
            return alive;
        }

        @Override
        public void close() {
            alive = false;
        }

        @Override
        public void sendFrame(byte[] payload) {
            sentFrame = payload.clone();
        }

        @Override
        public byte[] readFrame() throws IOException {
            byte[] frame = incoming.poll();
            if (frame == null) {
                throw new IOException("no incoming frame");
            }
            return frame;
        }
    }
}
