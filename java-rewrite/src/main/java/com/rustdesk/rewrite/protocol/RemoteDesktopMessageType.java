package com.rustdesk.rewrite.protocol;

public enum RemoteDesktopMessageType {
    SCREEN_FRAME("screen-frame"),
    INPUT_EVENT("input-event"),
    CLIPBOARD_TEXT("clipboard-text"),
    FILE_START("file-start"),
    FILE_CHUNK("file-chunk"),
    FILE_END("file-end"),
    AUDIO_FRAME("audio-frame");

    private final String wireName;

    RemoteDesktopMessageType(String wireName) {
        this.wireName = wireName;
    }

    public String wireName() {
        return wireName;
    }

    static RemoteDesktopMessageType fromWireName(String wireName) {
        for (RemoteDesktopMessageType type : values()) {
            if (type.wireName.equals(wireName)) {
                return type;
            }
        }
        throw new IllegalArgumentException("unknown remote desktop message type: " + wireName);
    }
}
