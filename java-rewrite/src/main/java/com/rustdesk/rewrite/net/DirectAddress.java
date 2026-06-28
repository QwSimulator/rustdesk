package com.rustdesk.rewrite.net;

public record DirectAddress(String host, int port) {
    public static final int DEFAULT_DIRECT_PORT = 21118;

    public DirectAddress {
        host = normalizeHost(host);
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("port must be between 1 and 65535");
        }
    }

    public static DirectAddress parse(String value) {
        String input = normalizeHost(value);
        if (input.startsWith("[")) {
            return parseBracketedHost(input);
        }
        if (isLikelyBareIpv6(input)) {
            return new DirectAddress(input, DEFAULT_DIRECT_PORT);
        }

        int separator = input.lastIndexOf(':');
        if (separator < 0) {
            return new DirectAddress(input, DEFAULT_DIRECT_PORT);
        }

        String host = input.substring(0, separator);
        String portText = input.substring(separator + 1);
        if (host.isBlank() || portText.isBlank()) {
            throw new IllegalArgumentException("direct address must be host or host:port");
        }
        return new DirectAddress(host, parsePort(portText));
    }

    public String endpoint() {
        if (host.indexOf(':') >= 0) {
            return "[" + host + "]:" + port;
        }
        return host + ":" + port;
    }

    private static DirectAddress parseBracketedHost(String input) {
        int closing = input.indexOf(']');
        if (closing <= 1) {
            throw new IllegalArgumentException("direct address must be host or host:port");
        }
        String host = input.substring(1, closing);
        if (closing == input.length() - 1) {
            return new DirectAddress(host, DEFAULT_DIRECT_PORT);
        }
        if (input.charAt(closing + 1) != ':') {
            throw new IllegalArgumentException("direct address must be host or host:port");
        }
        String portText = input.substring(closing + 2);
        if (portText.isBlank()) {
            throw new IllegalArgumentException("direct address must be host or host:port");
        }
        return new DirectAddress(host, parsePort(portText));
    }

    private static boolean isLikelyBareIpv6(String input) {
        return input.indexOf(':') != input.lastIndexOf(':');
    }

    private static int parsePort(String portText) {
        try {
            return Integer.parseInt(portText);
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException("port must be numeric", error);
        }
    }

    private static String normalizeHost(String value) {
        if (value == null) {
            throw new IllegalArgumentException("host is required");
        }
        String trimmed = value.trim();
        if (trimmed.isBlank()) {
            throw new IllegalArgumentException("host is required");
        }
        if (trimmed.indexOf('\n') >= 0 || trimmed.indexOf('\r') >= 0) {
            throw new IllegalArgumentException("host must not contain line breaks");
        }
        return trimmed;
    }
}
