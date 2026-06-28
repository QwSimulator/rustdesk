package com.rustdesk.rewrite.server;

import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.protocol.DirectSessionClientHello;
import com.rustdesk.rewrite.protocol.DirectSessionHandshake;
import com.rustdesk.rewrite.workspace.WorkspaceProfile;

import java.io.IOException;

public final class DirectAccessAuthenticatorTest {
    public static void main(String[] args) throws Exception {
        emptyExpectedTokenAllowsClientWithoutToken();
        emptyExpectedTokenRejectsClientTokenProof();
        matchingTokenIsAuthorized();
        legacyTokenFieldIsRejected();
        repeatedTokenProofIsRejected();
        missingOrDifferentTokenIsRejected();
    }

    private static void emptyExpectedTokenAllowsClientWithoutToken() throws IOException {
        DirectAccessAuthenticator authenticator = new DirectAccessAuthenticator("");

        TestSupport.assertTrue(
                authenticator.isAuthorized(DirectSessionHandshake.clientHello(profile())),
                "empty expected token");
    }

    private static void emptyExpectedTokenRejectsClientTokenProof() throws IOException {
        DirectAccessAuthenticator authenticator = new DirectAccessAuthenticator("");

        TestSupport.assertFalse(
                authenticator.isAuthorized(DirectSessionHandshake.clientHello(profile(), "secret-code")),
                "unexpected token proof");
    }

    private static void legacyTokenFieldIsRejected() {
        DirectAccessAuthenticator authenticator = new DirectAccessAuthenticator("secret-code");

        TestSupport.assertFalse(
                authenticator.isAuthorized(new DirectSessionClientHello(
                        "desk-a",
                        "Desk A",
                        "127.0.0.1:21118",
                        "secret-code")),
                "legacy token field");
    }

    private static void matchingTokenIsAuthorized() throws IOException {
        DirectAccessAuthenticator authenticator = new DirectAccessAuthenticator("secret-code");

        TestSupport.assertTrue(
                authenticator.isAuthorized(DirectSessionHandshake.clientHello(profile(), "secret-code")),
                "matching token");
    }

    private static void repeatedTokenProofIsRejected() throws IOException {
        DirectAccessAuthenticator authenticator = new DirectAccessAuthenticator("secret-code");
        byte[] clientHello = DirectSessionHandshake.clientHello(profile(), "secret-code");

        TestSupport.assertTrue(authenticator.isAuthorized(clientHello), "first proof use");
        TestSupport.assertFalse(authenticator.isAuthorized(clientHello), "repeated proof use");
    }

    private static void missingOrDifferentTokenIsRejected() throws IOException {
        DirectAccessAuthenticator authenticator = new DirectAccessAuthenticator("secret-code");

        TestSupport.assertFalse(
                authenticator.isAuthorized(DirectSessionHandshake.clientHello(profile())),
                "missing token");
        TestSupport.assertFalse(
                authenticator.isAuthorized(DirectSessionHandshake.clientHello(profile(), "wrong-code")),
                "different token");
    }

    private static WorkspaceProfile profile() {
        return WorkspaceProfile.direct("desk-a", "Desk A", "127.0.0.1:21118");
    }
}
