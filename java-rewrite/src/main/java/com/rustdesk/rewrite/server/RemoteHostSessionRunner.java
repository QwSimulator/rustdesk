package com.rustdesk.rewrite.server;

import com.rustdesk.rewrite.audio.AudioInput;
import com.rustdesk.rewrite.audio.RemoteAudioSender;
import com.rustdesk.rewrite.clipboard.LocalClipboard;
import com.rustdesk.rewrite.clipboard.LocalClipboardTextSource;
import com.rustdesk.rewrite.clipboard.RemoteClipboardReceiver;
import com.rustdesk.rewrite.clipboard.RemoteClipboardSyncRunner;
import com.rustdesk.rewrite.filetransfer.RemoteFileTransferReceiver;
import com.rustdesk.rewrite.input.RemoteInputController;
import com.rustdesk.rewrite.input.RemoteInputEventHandler;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessageType;
import com.rustdesk.rewrite.screen.ScreenCaptureSource;
import com.rustdesk.rewrite.screen.ScreenFramePublisher;
import com.rustdesk.rewrite.session.RemoteDesktopChannel;

import java.io.IOException;
import java.nio.file.Path;

public final class RemoteHostSessionRunner {
    private static final int DEFAULT_FRAME_INTERVAL_MILLIS = 100;

    private final ScreenCaptureSource screenCaptureSource;
    private final RemoteInputController inputController;
    private final LocalClipboard clipboard;
    private final RemoteClipboardSyncRunner clipboardSyncRunner;
    private final RemoteFileTransferReceiver fileReceiver;
    private final AudioInput audioInput;
    private final int frameIntervalMillis;
    private final int audioIntervalMillis;

    public RemoteHostSessionRunner(
            ScreenCaptureSource screenCaptureSource,
            RemoteInputController inputController) {
        this(screenCaptureSource, inputController, text -> {
        }, DEFAULT_FRAME_INTERVAL_MILLIS);
    }

    public RemoteHostSessionRunner(
            ScreenCaptureSource screenCaptureSource,
            RemoteInputController inputController,
            LocalClipboard clipboard) {
        this(screenCaptureSource, inputController, clipboard, DEFAULT_FRAME_INTERVAL_MILLIS);
    }

    public RemoteHostSessionRunner(
            ScreenCaptureSource screenCaptureSource,
            RemoteInputController inputController,
            int frameIntervalMillis) {
        this(screenCaptureSource, inputController, text -> {
        }, frameIntervalMillis);
    }

    public RemoteHostSessionRunner(
            ScreenCaptureSource screenCaptureSource,
            RemoteInputController inputController,
            LocalClipboard clipboard,
            int frameIntervalMillis) {
        if (screenCaptureSource == null) {
            throw new IllegalArgumentException("screenCaptureSource is required");
        }
        if (inputController == null) {
            throw new IllegalArgumentException("inputController is required");
        }
        if (clipboard == null) {
            throw new IllegalArgumentException("clipboard is required");
        }
        if (frameIntervalMillis < 1) {
            throw new IllegalArgumentException("frameIntervalMillis must be positive");
        }
        this.screenCaptureSource = screenCaptureSource;
        this.inputController = inputController;
        this.clipboard = clipboard;
        this.clipboardSyncRunner = null;
        this.fileReceiver = null;
        this.audioInput = null;
        this.frameIntervalMillis = frameIntervalMillis;
        this.audioIntervalMillis = 20;
    }

    public RemoteHostSessionRunner(
            ScreenCaptureSource screenCaptureSource,
            RemoteInputController inputController,
            LocalClipboard clipboard,
            AudioInput audioInput,
            int frameIntervalMillis,
            int audioIntervalMillis) {
        this(screenCaptureSource, inputController, clipboard, null, null, audioInput, frameIntervalMillis,
                RemoteClipboardSyncRunner.DEFAULT_POLL_INTERVAL_MILLIS, audioIntervalMillis);
    }

    public RemoteHostSessionRunner(
            ScreenCaptureSource screenCaptureSource,
            RemoteInputController inputController,
            LocalClipboard clipboard,
            Path fileDownloadDirectory,
            int frameIntervalMillis) {
        this(screenCaptureSource, inputController, clipboard, null, fileDownloadDirectory, frameIntervalMillis,
                RemoteClipboardSyncRunner.DEFAULT_POLL_INTERVAL_MILLIS);
    }

    public RemoteHostSessionRunner(
            ScreenCaptureSource screenCaptureSource,
            RemoteInputController inputController,
            LocalClipboard clipboard,
            LocalClipboardTextSource clipboardSource) {
        this(
                screenCaptureSource,
                inputController,
                clipboard,
                clipboardSource,
                null,
                DEFAULT_FRAME_INTERVAL_MILLIS,
                RemoteClipboardSyncRunner.DEFAULT_POLL_INTERVAL_MILLIS);
    }

    public RemoteHostSessionRunner(
            ScreenCaptureSource screenCaptureSource,
            RemoteInputController inputController,
            LocalClipboard clipboard,
            LocalClipboardTextSource clipboardSource,
            int frameIntervalMillis,
            int clipboardPollIntervalMillis) {
        this(screenCaptureSource, inputController, clipboard, clipboardSource, null, frameIntervalMillis, clipboardPollIntervalMillis);
    }

    public RemoteHostSessionRunner(
            ScreenCaptureSource screenCaptureSource,
            RemoteInputController inputController,
            LocalClipboard clipboard,
            LocalClipboardTextSource clipboardSource,
            Path fileDownloadDirectory,
            int frameIntervalMillis,
            int clipboardPollIntervalMillis) {
        this(screenCaptureSource, inputController, clipboard, clipboardSource, fileDownloadDirectory, null, frameIntervalMillis,
                clipboardPollIntervalMillis, 20);
    }

    public RemoteHostSessionRunner(
            ScreenCaptureSource screenCaptureSource,
            RemoteInputController inputController,
            LocalClipboard clipboard,
            LocalClipboardTextSource clipboardSource,
            Path fileDownloadDirectory,
            AudioInput audioInput,
            int frameIntervalMillis,
            int clipboardPollIntervalMillis,
            int audioIntervalMillis) {
        if (screenCaptureSource == null) {
            throw new IllegalArgumentException("screenCaptureSource is required");
        }
        if (inputController == null) {
            throw new IllegalArgumentException("inputController is required");
        }
        if (clipboard == null) {
            throw new IllegalArgumentException("clipboard is required");
        }
        if (frameIntervalMillis < 1) {
            throw new IllegalArgumentException("frameIntervalMillis must be positive");
        }
        if (audioIntervalMillis < 1) {
            throw new IllegalArgumentException("audioIntervalMillis must be positive");
        }
        this.screenCaptureSource = screenCaptureSource;
        this.inputController = inputController;
        this.clipboard = clipboard;
        this.clipboardSyncRunner = clipboardSource == null ? null : new RemoteClipboardSyncRunner(clipboardSource, clipboardPollIntervalMillis);
        try {
            this.fileReceiver = fileDownloadDirectory == null ? null : new RemoteFileTransferReceiver(fileDownloadDirectory);
        } catch (IOException error) {
            throw new IllegalArgumentException("fileDownloadDirectory is invalid", error);
        }
        this.audioInput = audioInput;
        this.frameIntervalMillis = frameIntervalMillis;
        this.audioIntervalMillis = audioIntervalMillis;
    }

    public void start(IncomingDirectSession session) {
        if (session == null) {
            throw new IllegalArgumentException("session is required");
        }
        startScreenThread(session);
        startClipboardThread(session);
        startAudioThread(session);
        startInputThread(session);
    }

    private void startScreenThread(IncomingDirectSession session) {
        Thread thread = new Thread(
                () -> publishScreenFrame(session),
                "remote-host-screen");
        thread.setDaemon(true);
        thread.start();
    }

    private void startClipboardThread(IncomingDirectSession session) {
        if (clipboardSyncRunner != null) {
            clipboardSyncRunner.start(session.handle(), "remote-host-clipboard");
        }
    }

    private void startAudioThread(IncomingDirectSession session) {
        if (audioInput == null) {
            return;
        }
        Thread thread = new Thread(
                () -> publishAudioFrame(session),
                "remote-host-audio");
        thread.setDaemon(true);
        thread.start();
    }

    private void startInputThread(IncomingDirectSession session) {
        Thread thread = new Thread(
                () -> receiveInput(session),
                "remote-host-input");
        thread.setDaemon(true);
        thread.start();
    }

    private void publishScreenFrame(IncomingDirectSession session) {
        ScreenFramePublisher publisher = new ScreenFramePublisher(
                screenCaptureSource,
                new RemoteDesktopChannel(session.handle()));
        while (session.handle().isAlive()) {
            try {
                publisher.publishNextFrame();
                Thread.sleep(frameIntervalMillis);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                return;
            } catch (IOException | RuntimeException error) {
                session.handle().close();
                return;
            }
        }
    }

    private void publishAudioFrame(IncomingDirectSession session) {
        RemoteAudioSender sender = new RemoteAudioSender(
                audioInput,
                new RemoteDesktopChannel(session.handle()));
        while (session.handle().isAlive()) {
            try {
                sender.publishNextFrame();
                Thread.sleep(audioIntervalMillis);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                return;
            } catch (IOException | RuntimeException error) {
                session.handle().close();
                return;
            }
        }
    }

    private void receiveInput(IncomingDirectSession session) {
        RemoteDesktopChannel channel = new RemoteDesktopChannel(session.handle());
        RemoteInputEventHandler inputHandler = new RemoteInputEventHandler(inputController);
        RemoteClipboardReceiver clipboardReceiver = new RemoteClipboardReceiver(clipboard);
        while (session.handle().isAlive()) {
            try {
                RemoteDesktopMessage message = channel.receive();
                if (message.type() == RemoteDesktopMessageType.INPUT_EVENT) {
                    inputHandler.handle(message);
                } else if (message.type() == RemoteDesktopMessageType.CLIPBOARD_TEXT) {
                    if (clipboardSyncRunner != null) {
                        clipboardSyncRunner.rememberRemoteText(message.payloadText());
                    }
                    clipboardReceiver.handle(message);
                } else if (isFileTransferMessage(message)) {
                    if (fileReceiver == null) {
                        throw new IOException("file transfer is not enabled");
                    }
                    fileReceiver.handle(message);
                } else {
                    throw new IOException("unexpected client message type: " + message.type());
                }
            } catch (IOException | RuntimeException error) {
                session.handle().close();
                return;
            }
        }
    }

    private static boolean isFileTransferMessage(RemoteDesktopMessage message) {
        return message.type() == RemoteDesktopMessageType.FILE_START
                || message.type() == RemoteDesktopMessageType.FILE_CHUNK
                || message.type() == RemoteDesktopMessageType.FILE_END;
    }
}
