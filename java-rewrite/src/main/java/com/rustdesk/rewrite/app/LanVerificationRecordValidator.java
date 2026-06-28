package com.rustdesk.rewrite.app;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class LanVerificationRecordValidator {
    private static final List<String> WORKFLOWS = List.of(
            "Screen rendering",
            "Remote input",
            "Clipboard",
            "File transfer",
            "Audio");

    private static final List<String> CHECKLIST_ITEMS = List.of(
            "Full local verification passed from a clean checkout.",
            "Packaged jar configured profiles/settings, ran diagnostics, and started Swing UI.",
            "Host service accepted and served a real remote client on another machine.",
            "Screen, input, clipboard, file transfer, and audio workflows were verified on a real LAN.",
            "Remaining gaps were implemented or explicitly accepted as out of scope.");

    private LanVerificationRecordValidator() {
    }

    public static Result validate(Path recordPath) throws IOException {
        if (recordPath == null) {
            throw new IllegalArgumentException("recordPath is required");
        }
        return validate(Files.readString(recordPath));
    }

    public static Result validate(String content) {
        String text = content == null ? "" : content;
        List<String> issues = new ArrayList<>();
        if (!text.contains("# RustDesk Java LAN Verification")) {
            issues.add("missing LAN verification title");
        }
        requireFilled(text, "- Owner:", "missing evidence owner", issues);
        requireFilled(text, "- Date:", "missing evidence date", issues);
        requireFilled(text, "- Java version:", "missing Java version", issues);
        requireFilled(text, "- Git revision:", "missing git revision", issues);
        requireFilled(text, "- Packaged jar path:", "missing packaged jar path", issues);
        requireFilled(text, "- Host IP:", "missing host machine details", issues);
        requireFilled(text, "- Direct IP port:", "missing host machine details", issues);
        requireFilled(text, "- Client IP:", "missing client machine details", issues);
        requireFilled(text, "- Network path to host:", "missing client machine details", issues);
        requirePreflightEvidence(text, "Host readiness:", "missing host readiness output", issues);
        requirePreflightEvidence(text, "Host listener:", "missing host listener output", issues);
        requirePreflightEvidence(text, "Client endpoint handshake:", "missing client endpoint handshake output", issues);
        requirePreflightEvidence(
                text,
                "Automated Direct IP workflow:",
                "missing automated Direct IP workflow output",
                issues);
        for (String workflow : WORKFLOWS) {
            if (!workflowAccepted(text, workflow)) {
                issues.add("workflow " + workflow + " is not PASS or ACCEPTED");
            }
        }
        for (String item : CHECKLIST_ITEMS) {
            if (!text.contains("- [x] " + item) && !text.contains("- [X] " + item)) {
                issues.add("completion checklist item is not checked: " + item);
            }
        }
        requireFilled(text, "Decision:", "missing completion decision", issues);
        return new Result(issues.isEmpty(), List.copyOf(issues));
    }

    private static void requireFilled(String text, String prefix, String issue, List<String> issues) {
        for (String line : text.split("\\R")) {
            if (line.trim().startsWith(prefix)) {
                String value = line.trim().substring(prefix.length()).trim();
                if (!value.isBlank()) {
                    return;
                }
            }
        }
        if (!issues.contains(issue)) {
            issues.add(issue);
        }
    }

    private static void requirePreflightEvidence(String text, String header, String issue, List<String> issues) {
        String[] lines = text.split("\\R");
        for (int index = 0; index < lines.length; index++) {
            String line = lines[index].trim();
            if (!line.startsWith(header)) {
                continue;
            }
            if (!line.substring(header.length()).trim().isBlank()) {
                return;
            }
            for (int next = index + 1; next < lines.length; next++) {
                String candidate = lines[next].trim();
                if (candidate.startsWith("```")) {
                    break;
                }
                if (filledPreflightDetail(candidate, "- Result:")
                        || filledPreflightDetail(candidate, "- Output summary:")) {
                    return;
                }
            }
            break;
        }
        if (!issues.contains(issue)) {
            issues.add(issue);
        }
    }

    private static boolean filledPreflightDetail(String line, String prefix) {
        return line.startsWith(prefix) && !line.substring(prefix.length()).trim().isBlank();
    }

    private static boolean workflowAccepted(String text, String workflow) {
        for (String line : text.split("\\R")) {
            if (!line.startsWith("| " + workflow + " |")) {
                continue;
            }
            String[] columns = line.split("\\|", -1);
            if (columns.length < 5) {
                return false;
            }
            String result = columns[3].trim().toUpperCase(Locale.ROOT);
            return result.equals("PASS") || result.equals("ACCEPTED");
        }
        return false;
    }

    public record Result(boolean valid, List<String> issues) {
        public Result {
            issues = issues == null ? List.of() : List.copyOf(issues);
        }

        public String toText() {
            if (valid) {
                return "LAN verification record: valid" + System.lineSeparator();
            }
            return "LAN verification record: invalid"
                    + System.lineSeparator()
                    + "- "
                    + String.join(System.lineSeparator() + "- ", issues)
                    + System.lineSeparator();
        }
    }
}
