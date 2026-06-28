package com.rustdesk.rewrite.app;

import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.server.DirectAccessServer;
import com.rustdesk.rewrite.server.IncomingDirectSession;

import java.net.InetAddress;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;

public final class DirectIpSelfTestTest {
    public static void main(String[] args) throws Exception {
        loopbackSelfTestCompletesHandshake();
        targetConnectionTestCompletesHandshakeWithAccessToken();
        workflowSelfTestExchangesProtocolMessages();
        lanWorkflowHostAndClientExchangeProtocolMessages();
        runnerWorkflowSelfTestDrivesRemoteDesktopRunners();
    }

    private static void loopbackSelfTestCompletesHandshake() throws Exception {
        DirectIpSelfTest.Result result = new DirectIpSelfTest().runLoopback();

        TestSupport.assertEquals("direct-self-test", result.profileId(), "profile id");
        TestSupport.assertTrue(result.port() > 0, "self test port");
        TestSupport.assertTrue(result.clientConnected(), "client connected");
        TestSupport.assertTrue(result.hostAccepted(), "host accepted");
    }

    private static void targetConnectionTestCompletesHandshakeWithAccessToken() throws Exception {
        ArrayBlockingQueue<IncomingDirectSession> sessions = new ArrayBlockingQueue<>(1);
        try (DirectAccessServer server = DirectAccessServer.start(
                InetAddress.getLoopbackAddress(),
                0,
                "secret-code",
                sessions::offer)) {
            DirectIpConnectionTest.Result result = new DirectIpConnectionTest(
                    "127.0.0.1:" + server.port(),
                    "secret-code")
                    .runConnectionTest();
            IncomingDirectSession incoming = sessions.poll(1, TimeUnit.SECONDS);

            TestSupport.assertTrue(result.connected(), "target connection connected");
            TestSupport.assertEquals("127.0.0.1:" + server.port(), result.target(), "target");
            TestSupport.assertTrue(incoming != null, "incoming target session");
            TestSupport.assertEquals("direct-connection-test", incoming.clientHelloData().profileId(), "profile id");
            incoming.handle().close();
        }
    }

    private static void workflowSelfTestExchangesProtocolMessages() throws Exception {
        DirectIpWorkflowSelfTest.Result result = new DirectIpWorkflowSelfTest().runLoopback();

        TestSupport.assertTrue(result.screenFrameRoundTrip(), "screen frame workflow");
        TestSupport.assertTrue(result.clipboardRoundTrip(), "clipboard workflow");
        TestSupport.assertTrue(result.inputRoundTrip(), "input workflow");
        TestSupport.assertTrue(result.fileRoundTrip(), "file workflow");
        TestSupport.assertTrue(result.audioRoundTrip(), "audio workflow");
    }

    private static void lanWorkflowHostAndClientExchangeProtocolMessages() throws Exception {
        try (DirectIpWorkflowHost.RunningHost host = new DirectIpWorkflowHost(
                InetAddress.getLoopbackAddress(),
                0,
                "secret-code",
                1_000)
                .start()) {
            DirectIpWorkflowSelfTest.Result clientResult = new DirectIpWorkflowClient(
                    "127.0.0.1:" + host.port(),
                    "secret-code")
                    .runWorkflow();
            DirectIpWorkflowSelfTest.Result hostResult = host.awaitResult();
            DirectIpWorkflowSelfTest.Result combined = clientResult.and(hostResult);

            TestSupport.assertTrue(combined.allPassed(), "LAN workflow host/client exchange");
        }
    }

    private static void runnerWorkflowSelfTestDrivesRemoteDesktopRunners() throws Exception {
        DirectIpRunnerWorkflowSelfTest.Result result = new DirectIpRunnerWorkflowSelfTest().runLoopback();

        TestSupport.assertTrue(result.clientRenderedScreen(), "client rendered screen");
        TestSupport.assertTrue(result.clientReceivedClipboard(), "client received clipboard");
        TestSupport.assertTrue(result.clientPlayedAudio(), "client played audio");
        TestSupport.assertTrue(result.hostReceivedInput(), "host received input");
        TestSupport.assertTrue(result.hostReceivedClipboard(), "host received clipboard");
        TestSupport.assertTrue(result.hostReceivedFile(), "host received file");
    }
}
