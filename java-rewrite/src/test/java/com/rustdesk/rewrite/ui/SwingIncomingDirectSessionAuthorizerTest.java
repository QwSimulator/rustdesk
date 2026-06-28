package com.rustdesk.rewrite.ui;

import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.protocol.DirectSessionClientHello;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class SwingIncomingDirectSessionAuthorizerTest {
    public static void main(String[] args) throws Exception {
        allowsSessionWhenUserApprovesPrompt();
        rejectsSessionWhenUserDeniesPrompt();
    }

    private static void allowsSessionWhenUserApprovesPrompt() throws IOException {
        RecordingConfirmation confirmation = new RecordingConfirmation(true);
        SwingIncomingDirectSessionAuthorizer authorizer = new SwingIncomingDirectSessionAuthorizer(confirmation);

        boolean allowed = authorizer.authorize(new DirectSessionClientHello(
                "desk-a",
                "Desk A",
                "127.0.0.1:21118"));

        TestSupport.assertTrue(allowed, "approved prompt");
        TestSupport.assertEquals(1, confirmation.messages.size(), "prompt count");
        TestSupport.assertTrue(confirmation.messages.get(0).contains("Desk A"), "prompt profile name");
        TestSupport.assertTrue(confirmation.messages.get(0).contains("127.0.0.1:21118"), "prompt target");
    }

    private static void rejectsSessionWhenUserDeniesPrompt() throws IOException {
        RecordingConfirmation confirmation = new RecordingConfirmation(false);
        SwingIncomingDirectSessionAuthorizer authorizer = new SwingIncomingDirectSessionAuthorizer(confirmation);

        boolean allowed = authorizer.authorize(new DirectSessionClientHello(
                "desk-b",
                "Desk B",
                "10.0.0.2:21118"));

        TestSupport.assertFalse(allowed, "denied prompt");
        TestSupport.assertEquals(1, confirmation.messages.size(), "prompt count");
    }

    private static final class RecordingConfirmation implements SwingIncomingDirectSessionAuthorizer.Confirmation {
        private final boolean decision;
        private final List<String> messages = new ArrayList<>();

        private RecordingConfirmation(boolean decision) {
            this.decision = decision;
        }

        @Override
        public boolean confirm(String title, String message) {
            messages.add(title + "\n" + message);
            return decision;
        }
    }
}
