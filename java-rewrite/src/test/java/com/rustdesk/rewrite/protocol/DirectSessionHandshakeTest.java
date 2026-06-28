package com.rustdesk.rewrite.protocol;

import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.workspace.WorkspaceProfile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

public final class DirectSessionHandshakeTest {
    public static void main(String[] args) throws IOException {
        clientHelloCarriesProfileIdentity();
        clientHelloCarriesOptionalAccessTokenProof();
        clientHelloParsesIntoStructuredFields();
        incompleteClientHelloIsRejected();
        peerAcceptedFrameIsRecognized();
        peerRejectedFrameProvidesReason();
        unexpectedPeerFrameIsRejected();
        duplicateClientHelloFieldIsRejected();
        duplicatePeerHelloFieldIsRejected();
        unknownClientHelloFieldIsRejected();
        unknownPeerHelloFieldIsRejected();
        clientHelloFieldValueLineBreaksAreRejected();
        peerHelloFieldValueLineBreaksAreRejected();
        legacyAccessTokenFieldIsRejected();
        clientHelloAccessTokenProofRequiresNonce();
        clientHelloAccessTokenNonceRequiresProof();
        clientHelloAccessTokenNonceMustBeHex();
        clientHelloAccessTokenProofMustBeSha256Hex();
    }

    private static void clientHelloCarriesProfileIdentity() {
        WorkspaceProfile profile = WorkspaceProfile.direct("desk-a", "Desk A", "127.0.0.1:21118");

        String hello = new String(DirectSessionHandshake.clientHello(profile), StandardCharsets.UTF_8);

        TestSupport.assertTrue(hello.startsWith("RDJ-DIRECT/1\n"), "handshake version");
        TestSupport.assertTrue(hello.contains("profile-id=desk-a\n"), "profile id");
        TestSupport.assertTrue(hello.contains("profile-name=Desk A\n"), "profile name");
        TestSupport.assertTrue(hello.contains("target=127.0.0.1:21118\n"), "target");
    }

    private static void clientHelloCarriesOptionalAccessTokenProof() throws IOException {
        WorkspaceProfile profile = WorkspaceProfile.direct("desk-a", "Desk A", "127.0.0.1:21118");

        byte[] frame = DirectSessionHandshake.clientHello(profile, "secret-code");
        String helloText = new String(frame, StandardCharsets.UTF_8);
        DirectSessionClientHello hello = DirectSessionHandshake.parseClientHello(frame);

        TestSupport.assertFalse(helloText.contains("access-token=secret-code\n"), "access token is not sent");
        TestSupport.assertTrue(helloText.contains("access-token-nonce="), "access token nonce field");
        TestSupport.assertTrue(helloText.contains("access-token-proof="), "access token proof field");
        TestSupport.assertFalse(hello.accessTokenNonce().isBlank(), "access token nonce");
        TestSupport.assertFalse(hello.accessTokenProof().isBlank(), "access token proof");
    }

    private static void clientHelloParsesIntoStructuredFields() throws IOException {
        WorkspaceProfile profile = WorkspaceProfile.direct("desk-a", "Desk A", "127.0.0.1:21118");

        DirectSessionClientHello hello = DirectSessionHandshake.parseClientHello(
                DirectSessionHandshake.clientHello(profile));

        TestSupport.assertEquals("desk-a", hello.profileId(), "profile id");
        TestSupport.assertEquals("Desk A", hello.profileName(), "profile name");
        TestSupport.assertEquals("127.0.0.1:21118", hello.target(), "target");
        TestSupport.assertEquals("", hello.accessToken(), "default access token");
        TestSupport.assertEquals("", hello.accessTokenNonce(), "default access token nonce");
        TestSupport.assertEquals("", hello.accessTokenProof(), "default access token proof");
    }

    private static void incompleteClientHelloIsRejected() {
        TestSupport.assertThrows(
                IOException.class,
                () -> DirectSessionHandshake.parseClientHello("RDJ-DIRECT/1\nprofile-id=desk-a\n".getBytes(StandardCharsets.UTF_8)),
                "incomplete client hello");
    }

    private static void peerAcceptedFrameIsRecognized() throws IOException {
        DirectSessionHandshake.requirePeerAccepted(DirectSessionHandshake.peerAccepted());
    }

    private static void peerRejectedFrameProvidesReason() {
        try {
            DirectSessionHandshake.requirePeerAccepted(DirectSessionHandshake.peerRejected("access token rejected"));
            throw new AssertionError("peer rejected: expected IOException");
        } catch (IOException error) {
            TestSupport.assertEquals(
                    "direct session handshake was rejected: access token rejected",
                    error.getMessage(),
                    "peer rejected reason");
        }
    }

    private static void unexpectedPeerFrameIsRejected() {
        TestSupport.assertThrows(
                IOException.class,
                () -> DirectSessionHandshake.requirePeerAccepted("nope".getBytes(StandardCharsets.UTF_8)),
                "unexpected peer frame");
    }

    private static void duplicateClientHelloFieldIsRejected() {
        byte[] frame = ("RDJ-DIRECT/1\n"
                + "profile-id=desk-a\n"
                + "profile-id=desk-b\n"
                + "profile-name=Desk A\n"
                + "target=127.0.0.1:21118\n").getBytes(StandardCharsets.UTF_8);

        TestSupport.assertThrows(
                IOException.class,
                () -> DirectSessionHandshake.parseClientHello(frame),
                "duplicate client hello field");
    }

    private static void duplicatePeerHelloFieldIsRejected() {
        byte[] frame = ("RDJ-DIRECT-PEER/1\n"
                + "accepted=false\n"
                + "accepted=false\n"
                + "reason=access token rejected\n").getBytes(StandardCharsets.UTF_8);

        TestSupport.assertThrows(
                IOException.class,
                () -> DirectSessionHandshake.requirePeerAccepted(frame),
                "duplicate peer hello field");
    }

    private static void unknownClientHelloFieldIsRejected() {
        byte[] frame = ("RDJ-DIRECT/1\n"
                + "profile-id=desk-a\n"
                + "profile-name=Desk A\n"
                + "target=127.0.0.1:21118\n"
                + "unexpected=true\n").getBytes(StandardCharsets.UTF_8);

        TestSupport.assertThrows(
                IOException.class,
                () -> DirectSessionHandshake.parseClientHello(frame),
                "unknown client hello field");
    }

    private static void unknownPeerHelloFieldIsRejected() {
        byte[] frame = ("RDJ-DIRECT-PEER/1\n"
                + "accepted=false\n"
                + "reason=access token rejected\n"
                + "unexpected=true\n").getBytes(StandardCharsets.UTF_8);

        TestSupport.assertThrows(
                IOException.class,
                () -> DirectSessionHandshake.requirePeerAccepted(frame),
                "unknown peer hello field");
    }

    private static void clientHelloFieldValueLineBreaksAreRejected() {
        byte[] frame = ("RDJ-DIRECT/1\n"
                + "profile-id=desk-a\r\n"
                + "profile-name=Desk A\n"
                + "target=127.0.0.1:21118\n").getBytes(StandardCharsets.UTF_8);

        TestSupport.assertThrows(
                IOException.class,
                () -> DirectSessionHandshake.parseClientHello(frame),
                "client hello field value line break");
    }

    private static void peerHelloFieldValueLineBreaksAreRejected() {
        byte[] frame = ("RDJ-DIRECT-PEER/1\n"
                + "accepted=false\n"
                + "reason=access token rejected\r\n").getBytes(StandardCharsets.UTF_8);

        TestSupport.assertThrows(
                IOException.class,
                () -> DirectSessionHandshake.requirePeerAccepted(frame),
                "peer hello field value line break");
    }

    private static void legacyAccessTokenFieldIsRejected() {
        byte[] frame = ("RDJ-DIRECT/1\n"
                + "profile-id=desk-a\n"
                + "profile-name=Desk A\n"
                + "target=127.0.0.1:21118\n"
                + "access-token=secret-code\n").getBytes(StandardCharsets.UTF_8);

        TestSupport.assertThrows(
                IOException.class,
                () -> DirectSessionHandshake.parseClientHello(frame),
                "legacy access token field");
    }

    private static void clientHelloAccessTokenProofRequiresNonce() {
        byte[] frame = ("RDJ-DIRECT/1\n"
                + "profile-id=desk-a\n"
                + "profile-name=Desk A\n"
                + "target=127.0.0.1:21118\n"
                + "access-token-proof=abc\n").getBytes(StandardCharsets.UTF_8);

        TestSupport.assertThrows(
                IOException.class,
                () -> DirectSessionHandshake.parseClientHello(frame),
                "access token proof without nonce");
    }

    private static void clientHelloAccessTokenNonceRequiresProof() {
        byte[] frame = ("RDJ-DIRECT/1\n"
                + "profile-id=desk-a\n"
                + "profile-name=Desk A\n"
                + "target=127.0.0.1:21118\n"
                + "access-token-nonce=abc\n").getBytes(StandardCharsets.UTF_8);

        TestSupport.assertThrows(
                IOException.class,
                () -> DirectSessionHandshake.parseClientHello(frame),
                "access token nonce without proof");
    }

    private static void clientHelloAccessTokenNonceMustBeHex() {
        byte[] frame = ("RDJ-DIRECT/1\n"
                + "profile-id=desk-a\n"
                + "profile-name=Desk A\n"
                + "target=127.0.0.1:21118\n"
                + "access-token-nonce=not-hex\n"
                + "access-token-proof=0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef\n")
                .getBytes(StandardCharsets.UTF_8);

        TestSupport.assertThrows(
                IOException.class,
                () -> DirectSessionHandshake.parseClientHello(frame),
                "access token nonce hex format");
    }

    private static void clientHelloAccessTokenProofMustBeSha256Hex() {
        byte[] frame = ("RDJ-DIRECT/1\n"
                + "profile-id=desk-a\n"
                + "profile-name=Desk A\n"
                + "target=127.0.0.1:21118\n"
                + "access-token-nonce=0123456789abcdef0123456789abcdef\n"
                + "access-token-proof=not-hex\n").getBytes(StandardCharsets.UTF_8);

        TestSupport.assertThrows(
                IOException.class,
                () -> DirectSessionHandshake.parseClientHello(frame),
                "access token proof hex format");
    }
}
