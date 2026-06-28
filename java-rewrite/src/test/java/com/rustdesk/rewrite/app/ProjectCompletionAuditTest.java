package com.rustdesk.rewrite.app;

import com.rustdesk.rewrite.net.TestSupport;

import java.util.List;

public final class ProjectCompletionAuditTest {
    public static void main(String[] args) throws Exception {
        auditPassesOnlyWhenReadinessAndLanRecordAreValid();
        auditFailsWhenReadinessFails();
        auditFailsWhenLanRecordIsInvalid();
    }

    private static void auditPassesOnlyWhenReadinessAndLanRecordAreValid() throws Exception {
        ProjectCompletionAudit.Report report = new ProjectCompletionAudit(
                () -> new DeploymentReadinessCheck.Report(true, List.of("readiness ok")),
                () -> new LanVerificationRecordValidator.Result(true, List.of()))
                .runAudit();

        TestSupport.assertTrue(report.complete(), "completion audit passes");
        TestSupport.assertTrue(report.toText().contains("project-completion: ready"), "ready output");
        TestSupport.assertTrue(report.toText().contains("readiness ok"), "readiness details");
        TestSupport.assertTrue(report.toText().contains("LAN verification record: valid"), "LAN details");
    }

    private static void auditFailsWhenReadinessFails() throws Exception {
        ProjectCompletionAudit.Report report = new ProjectCompletionAudit(
                () -> new DeploymentReadinessCheck.Report(false, List.of("direct-loopback: failed")),
                () -> new LanVerificationRecordValidator.Result(true, List.of()))
                .runAudit();

        TestSupport.assertFalse(report.complete(), "completion audit fails readiness");
        TestSupport.assertTrue(report.toText().contains("project-completion: incomplete"), "incomplete output");
        TestSupport.assertTrue(report.toText().contains("deployment readiness failed"), "readiness failure");
    }

    private static void auditFailsWhenLanRecordIsInvalid() throws Exception {
        ProjectCompletionAudit.Report report = new ProjectCompletionAudit(
                () -> new DeploymentReadinessCheck.Report(true, List.of("readiness ok")),
                () -> new LanVerificationRecordValidator.Result(false, List.of("missing host machine details")))
                .runAudit();

        TestSupport.assertFalse(report.complete(), "completion audit fails LAN record");
        TestSupport.assertTrue(report.toText().contains("LAN verification record failed"), "LAN failure");
        TestSupport.assertTrue(report.toText().contains("missing host machine details"), "LAN issue");
    }
}
