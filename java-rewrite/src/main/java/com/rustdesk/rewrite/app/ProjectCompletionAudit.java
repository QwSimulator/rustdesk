package com.rustdesk.rewrite.app;

import java.util.ArrayList;
import java.util.List;

public final class ProjectCompletionAudit {
    private final ReadinessProbe readinessProbe;
    private final LanRecordProbe lanRecordProbe;

    ProjectCompletionAudit(ReadinessProbe readinessProbe, LanRecordProbe lanRecordProbe) {
        if (readinessProbe == null) {
            throw new IllegalArgumentException("readinessProbe is required");
        }
        if (lanRecordProbe == null) {
            throw new IllegalArgumentException("lanRecordProbe is required");
        }
        this.readinessProbe = readinessProbe;
        this.lanRecordProbe = lanRecordProbe;
    }

    public Report runAudit() throws Exception {
        DeploymentReadinessCheck.Report readiness = readinessProbe.run();
        LanVerificationRecordValidator.Result lanRecord = lanRecordProbe.run();
        List<String> lines = new ArrayList<>();
        List<String> issues = new ArrayList<>();
        if (!readiness.ready()) {
            issues.add("deployment readiness failed");
        }
        if (!lanRecord.valid()) {
            issues.add("LAN verification record failed");
        }
        boolean complete = issues.isEmpty();
        lines.add("project-completion: " + (complete ? "ready" : "incomplete"));
        lines.add("");
        lines.add("## Deployment readiness");
        lines.addAll(readiness.lines());
        lines.add("");
        lines.add("## LAN verification record");
        lines.add(lanRecord.toText().trim());
        if (!lanRecord.issues().isEmpty()) {
            lines.addAll(lanRecord.issues());
        }
        if (!issues.isEmpty()) {
            lines.add("");
            lines.add("## Blocking issues");
            for (String issue : issues) {
                lines.add("- " + issue);
            }
        }
        return new Report(complete, List.copyOf(lines));
    }

    @FunctionalInterface
    interface ReadinessProbe {
        DeploymentReadinessCheck.Report run() throws Exception;
    }

    @FunctionalInterface
    interface LanRecordProbe {
        LanVerificationRecordValidator.Result run() throws Exception;
    }

    public record Report(boolean complete, List<String> lines) {
        public Report {
            lines = lines == null ? List.of() : List.copyOf(lines);
        }

        public String toText() {
            return String.join(System.lineSeparator(), lines) + System.lineSeparator();
        }
    }
}
