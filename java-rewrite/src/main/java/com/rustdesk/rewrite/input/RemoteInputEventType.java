package com.rustdesk.rewrite.input;

public enum RemoteInputEventType {
    MOUSE_MOVE("mouse.move"),
    MOUSE_DOWN("mouse.down"),
    MOUSE_UP("mouse.up"),
    KEY_DOWN("key.down"),
    KEY_UP("key.up");

    private final String wireName;

    RemoteInputEventType(String wireName) {
        this.wireName = wireName;
    }

    static RemoteInputEventType fromWireName(String wireName) {
        for (RemoteInputEventType type : values()) {
            if (type.wireName.equals(wireName)) {
                return type;
            }
        }
        throw new IllegalArgumentException("unknown input event type: " + wireName);
    }
}
