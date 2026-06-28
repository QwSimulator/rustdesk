package com.rustdesk.rewrite.app;

@FunctionalInterface
public interface DirectWorkflowClientFactory {
    DirectSelfTestRunner create(String target, String accessToken);
}
