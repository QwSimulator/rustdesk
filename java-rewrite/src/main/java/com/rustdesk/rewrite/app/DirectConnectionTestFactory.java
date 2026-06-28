package com.rustdesk.rewrite.app;

@FunctionalInterface
public interface DirectConnectionTestFactory {
    DirectSelfTestRunner create(String target, String accessToken);
}
