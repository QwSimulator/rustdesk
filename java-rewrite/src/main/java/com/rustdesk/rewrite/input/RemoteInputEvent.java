package com.rustdesk.rewrite.input;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public record RemoteInputEvent(RemoteInputEventType type, int x, int y, int keyCode, int button) {
    public RemoteInputEvent {
        if (type == null) {
            throw new IllegalArgumentException("type is required");
        }
        switch (type) {
            case MOUSE_MOVE -> {
                if (x < 0 || y < 0) {
                    throw new IllegalArgumentException("input event mouse coordinates must not be negative");
                }
                if (keyCode != 0 || button != 0) {
                    throw new IllegalArgumentException("input event mouse move fields are invalid");
                }
            }
            case MOUSE_DOWN, MOUSE_UP -> {
                if (button < 1 || button > 3) {
                    throw new IllegalArgumentException("unsupported mouse button: " + button);
                }
                if (x != 0 || y != 0 || keyCode != 0) {
                    throw new IllegalArgumentException("input event mouse button fields are invalid");
                }
            }
            case KEY_DOWN, KEY_UP -> {
                if (keyCode <= 0) {
                    throw new IllegalArgumentException("input event key code must be positive");
                }
                if (x != 0 || y != 0 || button != 0) {
                    throw new IllegalArgumentException("input event key fields are invalid");
                }
            }
        }
    }

    public RemoteInputEvent(RemoteInputEventType type, int x, int y, int keyCode) {
        this(type, x, y, keyCode, 0);
    }

    public static RemoteInputEvent parse(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("input event text is required");
        }
        String[] parts = text.trim().split("\\s+");
        RemoteInputEventType type = RemoteInputEventType.fromWireName(parts[0]);
        Map<String, String> values = values(parts);
        return switch (type) {
            case MOUSE_MOVE -> {
                requireOnlyFields(values, Set.of("x", "y"));
                yield new RemoteInputEvent(
                        type,
                        requiredNonNegativeInteger(values, "x"),
                        requiredNonNegativeInteger(values, "y"),
                        0,
                        0);
            }
            case MOUSE_DOWN, MOUSE_UP -> {
                requireOnlyFields(values, Set.of("button"));
                yield new RemoteInputEvent(
                        type,
                        0,
                        0,
                        0,
                        requiredMouseButton(values));
            }
            case KEY_DOWN, KEY_UP -> {
                requireOnlyFields(values, Set.of("code"));
                yield new RemoteInputEvent(
                        type,
                        0,
                        0,
                        requiredKeyCode(values),
                        0);
            }
        };
    }

    private static Map<String, String> values(String[] parts) {
        Map<String, String> values = new LinkedHashMap<>();
        for (int index = 1; index < parts.length; index++) {
            int separator = parts[index].indexOf('=');
            if (separator <= 0 || separator == parts[index].length() - 1) {
                throw new IllegalArgumentException("input event field is invalid");
            }
            String key = parts[index].substring(0, separator);
            if (values.containsKey(key)) {
                throw new IllegalArgumentException("input event field is duplicated: " + key);
            }
            values.put(key, parts[index].substring(separator + 1));
        }
        return values;
    }

    private static int requiredInteger(Map<String, String> values, String key) {
        String value = values.get(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("input event " + key + " is required");
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException("input event " + key + " is invalid", error);
        }
    }

    private static int requiredNonNegativeInteger(Map<String, String> values, String key) {
        int value = requiredInteger(values, key);
        if (value < 0) {
            throw new IllegalArgumentException("input event " + key + " must not be negative");
        }
        return value;
    }

    private static int requiredMouseButton(Map<String, String> values) {
        int button = requiredInteger(values, "button");
        if (button < 1 || button > 3) {
            throw new IllegalArgumentException("unsupported mouse button: " + button);
        }
        return button;
    }

    private static int requiredKeyCode(Map<String, String> values) {
        int keyCode = requiredInteger(values, "code");
        if (keyCode <= 0) {
            throw new IllegalArgumentException("input event key code must be positive");
        }
        return keyCode;
    }

    private static void requireOnlyFields(Map<String, String> values, Set<String> allowedFields) {
        for (String key : values.keySet()) {
            if (!allowedFields.contains(key)) {
                throw new IllegalArgumentException("input event field is unexpected: " + key);
            }
        }
    }
}
