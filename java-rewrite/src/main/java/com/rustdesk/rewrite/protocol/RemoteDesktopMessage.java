package com.rustdesk.rewrite.protocol;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public record RemoteDesktopMessage(
        RemoteDesktopMessageType type,
        int width,
        int height,
        String encoding,
        byte[] payload) {
    private static final String VERSION = "RDJ-MSG/1";
    private static final byte[] HEADER_END = "\n\n".getBytes(StandardCharsets.UTF_8);
    private static final String FILE_NAME_FIELD = "name-base64";
    private static final String FILE_SIZE_FIELD = "size";
    private static final Set<String> COMMON_HEADER_FIELDS = Set.of("type", "encoding", "payload-length");
    private static final Set<String> FILE_START_FIELDS = Set.of(FILE_NAME_FIELD, FILE_SIZE_FIELD);
    private static final Set<String> FILE_END_FIELDS = Set.of(FILE_NAME_FIELD);
    private static final Set<String> SCREEN_FRAME_HEADER_FIELDS = Set.of(
            "type",
            "encoding",
            "payload-length",
            "width",
            "height");

    public RemoteDesktopMessage {
        if (type == null) {
            throw new IllegalArgumentException("type is required");
        }
        encoding = requireHeaderValue(encoding, "encoding");
        if (payload == null) {
            throw new IllegalArgumentException("payload is required");
        }
        payload = payload.clone();
    }

    public static RemoteDesktopMessage screenFrame(int width, int height, String encoding, byte[] payload) {
        if (width <= 0) {
            throw new IllegalArgumentException("width must be positive");
        }
        if (height <= 0) {
            throw new IllegalArgumentException("height must be positive");
        }
        return new RemoteDesktopMessage(RemoteDesktopMessageType.SCREEN_FRAME, width, height, encoding, payload);
    }

    public static RemoteDesktopMessage inputEvent(String eventText) {
        if (eventText == null || eventText.isBlank()) {
            throw new IllegalArgumentException("eventText is required");
        }
        return new RemoteDesktopMessage(
                RemoteDesktopMessageType.INPUT_EVENT,
                0,
                0,
                "text/plain",
                eventText.getBytes(StandardCharsets.UTF_8));
    }

    public static RemoteDesktopMessage clipboardText(String text) {
        if (text == null) {
            throw new IllegalArgumentException("text is required");
        }
        return new RemoteDesktopMessage(
                RemoteDesktopMessageType.CLIPBOARD_TEXT,
                0,
                0,
                "text/plain; charset=utf-8",
                text.getBytes(StandardCharsets.UTF_8));
    }

    public static RemoteDesktopMessage fileStart(String fileName, long fileSize) {
        if (fileSize < 0) {
            throw new IllegalArgumentException("fileSize must not be negative");
        }
        return new RemoteDesktopMessage(
                RemoteDesktopMessageType.FILE_START,
                0,
                0,
                "text/plain; charset=utf-8",
                fileMetadataPayload(fileName, fileSize));
    }

    public static RemoteDesktopMessage fileChunk(byte[] payload) {
        if (payload == null) {
            throw new IllegalArgumentException("payload is required");
        }
        return new RemoteDesktopMessage(
                RemoteDesktopMessageType.FILE_CHUNK,
                0,
                0,
                "application/octet-stream",
                payload);
    }

    public static RemoteDesktopMessage fileEnd(String fileName) {
        return new RemoteDesktopMessage(
                RemoteDesktopMessageType.FILE_END,
                0,
                0,
                "text/plain; charset=utf-8",
                fileNamePayload(fileName));
    }

    public static RemoteDesktopMessage audioFrame(String encoding, byte[] payload) {
        if (payload == null) {
            throw new IllegalArgumentException("payload is required");
        }
        return new RemoteDesktopMessage(
                RemoteDesktopMessageType.AUDIO_FRAME,
                0,
                0,
                encoding,
                payload);
    }

    public byte[] encode() throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        StringBuilder header = new StringBuilder()
                .append(VERSION).append('\n')
                .append("type=").append(type.wireName()).append('\n')
                .append("encoding=").append(encoding).append('\n')
                .append("payload-length=").append(payload.length).append('\n');
        if (type == RemoteDesktopMessageType.SCREEN_FRAME) {
            header.append("width=").append(width).append('\n')
                    .append("height=").append(height).append('\n');
        }
        header.append('\n');
        output.write(header.toString().getBytes(StandardCharsets.UTF_8));
        output.write(payload);
        return output.toByteArray();
    }

    public static RemoteDesktopMessage decode(byte[] wire) throws IOException {
        if (wire == null) {
            throw new IllegalArgumentException("wire is required");
        }
        int payloadStart = headerEnd(wire);
        if (payloadStart < 0) {
            throw new IOException("remote desktop message header is incomplete");
        }

        String headerText = new String(wire, 0, payloadStart - HEADER_END.length, StandardCharsets.UTF_8);
        String[] lines = headerText.split("\\n");
        if (lines.length == 0 || !VERSION.equals(lines[0])) {
            throw new IOException("remote desktop message version is invalid");
        }

        Map<String, String> values = new LinkedHashMap<>();
        for (int index = 1; index < lines.length; index++) {
            String line = lines[index];
            int separator = line.indexOf('=');
            if (separator <= 0) {
                throw new IOException("remote desktop message field is invalid");
            }
            putUnique(values, line.substring(0, separator), line.substring(separator + 1), "remote desktop message");
        }

        RemoteDesktopMessageType type = type(required(values, "type"));
        requireKnownHeaderFields(values, type);
        int payloadLength = nonNegativeInteger(required(values, "payload-length"), "payload-length");
        byte[] payload = Arrays.copyOfRange(wire, payloadStart, wire.length);
        if (payload.length != payloadLength) {
            throw new IOException("remote desktop message payload length is invalid");
        }

        int width = 0;
        int height = 0;
        if (type == RemoteDesktopMessageType.SCREEN_FRAME) {
            width = positiveInteger(required(values, "width"), "width");
            height = positiveInteger(required(values, "height"), "height");
        }
        try {
            return new RemoteDesktopMessage(type, width, height, required(values, "encoding"), payload);
        } catch (IllegalArgumentException error) {
            throw new IOException(error.getMessage(), error);
        }
    }

    public String payloadText() {
        return new String(payload, StandardCharsets.UTF_8);
    }

    public String fileName() throws IOException {
        if (type != RemoteDesktopMessageType.FILE_START && type != RemoteDesktopMessageType.FILE_END) {
            throw new IOException("remote desktop message is not file metadata");
        }
        return decodeFileName(required(filePayloadFields(), FILE_NAME_FIELD));
    }

    public long fileSize() throws IOException {
        if (type != RemoteDesktopMessageType.FILE_START) {
            throw new IOException("remote desktop message is not file start");
        }
        String value = required(filePayloadFields(), FILE_SIZE_FIELD);
        try {
            long size = Long.parseLong(value);
            if (size < 0) {
                throw new IOException("remote desktop file size must not be negative");
            }
            return size;
        } catch (NumberFormatException error) {
            throw new IOException("remote desktop file size is invalid", error);
        }
    }

    @Override
    public byte[] payload() {
        return payload.clone();
    }

    private static int headerEnd(byte[] wire) {
        for (int index = 0; index <= wire.length - HEADER_END.length; index++) {
            if (wire[index] == HEADER_END[0] && wire[index + 1] == HEADER_END[1]) {
                return index + HEADER_END.length;
            }
        }
        return -1;
    }

    private static RemoteDesktopMessageType type(String wireName) throws IOException {
        try {
            return RemoteDesktopMessageType.fromWireName(wireName);
        } catch (IllegalArgumentException error) {
            throw new IOException(error.getMessage(), error);
        }
    }

    private static int positiveInteger(String value, String fieldName) throws IOException {
        int integer = integer(value, fieldName);
        if (integer <= 0) {
            throw new IOException("remote desktop message " + fieldName + " must be positive");
        }
        return integer;
    }

    private static int nonNegativeInteger(String value, String fieldName) throws IOException {
        int integer = integer(value, fieldName);
        if (integer < 0) {
            throw new IOException("remote desktop message " + fieldName + " must not be negative");
        }
        return integer;
    }

    private static int integer(String value, String fieldName) throws IOException {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException error) {
            throw new IOException("remote desktop message " + fieldName + " is invalid", error);
        }
    }

    private static String required(Map<String, String> values, String key) throws IOException {
        String value = values.get(key);
        if (value == null || value.isBlank()) {
            throw new IOException("remote desktop message " + key + " is required");
        }
        return value;
    }

    private static String requireHeaderValue(String value, String fieldName) {
        if (value == null) {
            throw new IllegalArgumentException(fieldName + " is required");
        }
        if (value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0) {
            throw new IllegalArgumentException(fieldName + " must not contain line breaks");
        }
        String trimmed = value.trim();
        if (trimmed.isBlank()) {
            throw new IllegalArgumentException(fieldName + " is required");
        }
        return trimmed;
    }

    private Map<String, String> filePayloadFields() throws IOException {
        Map<String, String> values = new LinkedHashMap<>();
        String[] lines = payloadText().split("\\n");
        Set<String> allowedFields = type == RemoteDesktopMessageType.FILE_START ? FILE_START_FIELDS : FILE_END_FIELDS;
        for (String line : lines) {
            if (line.isBlank()) {
                continue;
            }
            int separator = line.indexOf('=');
            if (separator <= 0) {
                throw new IOException("remote desktop file field is invalid");
            }
            String key = line.substring(0, separator);
            if (!allowedFields.contains(key)) {
                throw new IOException("remote desktop file field is unknown: " + key);
            }
            putUnique(values, key, line.substring(separator + 1), "remote desktop file");
        }
        return values;
    }

    private static void putUnique(Map<String, String> values, String key, String value, String context) throws IOException {
        if (values.containsKey(key)) {
            throw new IOException(context + " field is duplicated: " + key);
        }
        values.put(key, value);
    }

    private static void requireKnownHeaderFields(
            Map<String, String> values,
            RemoteDesktopMessageType type) throws IOException {
        Set<String> allowedFields = type == RemoteDesktopMessageType.SCREEN_FRAME
                ? SCREEN_FRAME_HEADER_FIELDS
                : COMMON_HEADER_FIELDS;
        for (String key : values.keySet()) {
            if (!allowedFields.contains(key)) {
                throw new IOException("remote desktop message field is unknown: " + key);
            }
        }
    }

    private static byte[] fileMetadataPayload(String fileName, long fileSize) {
        return (fileNamePayloadText(fileName)
                + FILE_SIZE_FIELD + "=" + fileSize + "\n").getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] fileNamePayload(String fileName) {
        return fileNamePayloadText(fileName).getBytes(StandardCharsets.UTF_8);
    }

    private static String fileNamePayloadText(String fileName) {
        String name = requireFileName(fileName);
        return FILE_NAME_FIELD + "="
                + Base64.getEncoder().encodeToString(name.getBytes(StandardCharsets.UTF_8))
                + "\n";
    }

    private static String requireFileName(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            throw new IllegalArgumentException("fileName is required");
        }
        return fileName;
    }

    private static String decodeFileName(String value) throws IOException {
        try {
            byte[] decoded = Base64.getDecoder().decode(value);
            return new String(decoded, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException error) {
            throw new IOException("remote desktop file name is invalid", error);
        }
    }
}
