package com.rustdesk.rewrite.ui;

import com.rustdesk.rewrite.audio.AudioOutput;
import com.rustdesk.rewrite.audio.RemoteAudioReceiver;
import com.rustdesk.rewrite.clipboard.LocalClipboard;
import com.rustdesk.rewrite.clipboard.LocalClipboardTextSource;
import com.rustdesk.rewrite.clipboard.RemoteClipboardReceiver;
import com.rustdesk.rewrite.clipboard.RemoteClipboardSyncRunner;
import com.rustdesk.rewrite.filetransfer.RemoteFileTransferReceiver;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessageType;
import com.rustdesk.rewrite.session.ActiveRemoteSession;
import com.rustdesk.rewrite.session.RemoteDesktopChannel;

import java.io.IOException;
import java.nio.file.Path;

public final class RemoteScreenSessionRunner {
    private final WorkspacePanel panel;
    private final UiDispatcher uiDispatcher;
    private final RemoteClipboardReceiver clipboardReceiver;
    private final RemoteClipboardSyncRunner clipboardSyncRunner;
    private final RemoteFileTransferReceiver fileReceiver;
    private final RemoteAudioReceiver audioReceiver;

    public RemoteScreenSessionRunner(WorkspacePanel panel, UiDispatcher uiDispatcher) {
        this(panel, uiDispatcher, text -> {
        }, null, RemoteClipboardSyncRunner.DEFAULT_POLL_INTERVAL_MILLIS, null, null);
    }

    public RemoteScreenSessionRunner(WorkspacePanel panel, UiDispatcher uiDispatcher, LocalClipboard clipboard) {
        this(panel, uiDispatcher, clipboard, null, RemoteClipboardSyncRunner.DEFAULT_POLL_INTERVAL_MILLIS, null, null);
    }

    public RemoteScreenSessionRunner(
            WorkspacePanel panel,
            UiDispatcher uiDispatcher,
            LocalClipboard clipboard,
            Path fileDownloadDirectory) throws IOException {
        this(panel, uiDispatcher, clipboard, null, RemoteClipboardSyncRunner.DEFAULT_POLL_INTERVAL_MILLIS, fileDownloadDirectory, null);
    }

    public RemoteScreenSessionRunner(
            WorkspacePanel panel,
            UiDispatcher uiDispatcher,
            LocalClipboard clipboard,
            AudioOutput audioOutput) {
        this(panel, uiDispatcher, clipboard, null, RemoteClipboardSyncRunner.DEFAULT_POLL_INTERVAL_MILLIS, null, audioOutput);
    }

    public RemoteScreenSessionRunner(
            WorkspacePanel panel,
            UiDispatcher uiDispatcher,
            LocalClipboard clipboard,
            LocalClipboardTextSource clipboardSource) {
        this(panel, uiDispatcher, clipboard, clipboardSource, RemoteClipboardSyncRunner.DEFAULT_POLL_INTERVAL_MILLIS, null, null);
    }

    public RemoteScreenSessionRunner(
            WorkspacePanel panel,
            UiDispatcher uiDispatcher,
            LocalClipboard clipboard,
            LocalClipboardTextSource clipboardSource,
            int clipboardPollIntervalMillis) {
        this(panel, uiDispatcher, clipboard, clipboardSource, clipboardPollIntervalMillis, null, null);
    }

    public RemoteScreenSessionRunner(
            WorkspacePanel panel,
            UiDispatcher uiDispatcher,
            LocalClipboard clipboard,
            LocalClipboardTextSource clipboardSource,
            int clipboardPollIntervalMillis,
            Path fileDownloadDirectory) {
        this(panel, uiDispatcher, clipboard, clipboardSource, clipboardPollIntervalMillis, fileDownloadDirectory, null);
    }

    public RemoteScreenSessionRunner(
            WorkspacePanel panel,
            UiDispatcher uiDispatcher,
            LocalClipboard clipboard,
            LocalClipboardTextSource clipboardSource,
            int clipboardPollIntervalMillis,
            Path fileDownloadDirectory,
            AudioOutput audioOutput) {
        if (panel == null) {
            throw new IllegalArgumentException("panel is required");
        }
        if (uiDispatcher == null) {
            throw new IllegalArgumentException("uiDispatcher is required");
        }
        if (clipboard == null) {
            throw new IllegalArgumentException("clipboard is required");
        }
        this.panel = panel;
        this.uiDispatcher = uiDispatcher;
        this.clipboardReceiver = new RemoteClipboardReceiver(clipboard);
        this.clipboardSyncRunner = clipboardSource == null
                ? null
                : new RemoteClipboardSyncRunner(clipboardSource, clipboardPollIntervalMillis);
        try {
            this.fileReceiver = fileDownloadDirectory == null ? null : new RemoteFileTransferReceiver(fileDownloadDirectory);
        } catch (IOException error) {
            throw new IllegalArgumentException("fileDownloadDirectory is invalid", error);
        }
        this.audioReceiver = audioOutput == null ? null : new RemoteAudioReceiver(audioOutput);
    }

    public void start(ActiveRemoteSession session) {
        if (session == null) {
            throw new IllegalArgumentException("session is required");
        }
        if (clipboardSyncRunner != null) {
            clipboardSyncRunner.start(session.handle(), "remote-clipboard-" + session.profile().id());
        }
        Thread thread = new Thread(
                () -> receiveMessages(session),
                "remote-screen-" + session.profile().id());
        thread.setDaemon(true);
        thread.start();
    }

    private void receiveMessages(ActiveRemoteSession session) {
        RemoteDesktopChannel channel = new RemoteDesktopChannel(session.handle());
        while (session.isAlive()) {
            try {
                RemoteDesktopMessage message = channel.receive();
                handle(session, message);
            } catch (IOException | RuntimeException error) {
                session.handle().close();
                return;
            }
        }
    }

    private void handle(ActiveRemoteSession session, RemoteDesktopMessage message) throws IOException {
        if (message.type() == RemoteDesktopMessageType.SCREEN_FRAME) {
            uiDispatcher.dispatch(() -> showFrame(session, message));
            return;
        }
        if (message.type() == RemoteDesktopMessageType.CLIPBOARD_TEXT) {
            if (clipboardSyncRunner != null) {
                clipboardSyncRunner.rememberRemoteText(message.payloadText());
            }
            clipboardReceiver.handle(message);
            return;
        }
        if (isFileTransferMessage(message)) {
            if (fileReceiver == null) {
                throw new IOException("file transfer is not enabled");
            }
            fileReceiver.handle(message);
            return;
        }
        if (message.type() == RemoteDesktopMessageType.AUDIO_FRAME) {
            if (audioReceiver == null) {
                throw new IOException("audio output is not enabled");
            }
            audioReceiver.handle(message);
            return;
        }
        throw new IOException("unexpected host message type: " + message.type());
    }

    private static boolean isFileTransferMessage(RemoteDesktopMessage message) {
        return message.type() == RemoteDesktopMessageType.FILE_START
                || message.type() == RemoteDesktopMessageType.FILE_CHUNK
                || message.type() == RemoteDesktopMessageType.FILE_END;
    }

    private void showFrame(ActiveRemoteSession session, RemoteDesktopMessage message) {
        try {
            panel.showRemoteFrame(message);
        } catch (IOException error) {
            panel.showError("远程屏幕帧失败: " + error.getMessage());
            session.handle().close();
        }
    }
}
