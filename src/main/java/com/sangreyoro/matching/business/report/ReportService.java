package com.sangreyoro.matching.business.report;

import com.sangreyoro.matching.data.NotificationRepository;
import com.sangreyoro.matching.data.ReportRepository;
import com.sangreyoro.matching.domain.ModerationDecision;
import com.sangreyoro.matching.domain.Notification;
import com.sangreyoro.matching.domain.Report;
import com.sangreyoro.matching.domain.ReportReason;
import com.sangreyoro.matching.domain.ReportTarget;
import com.sangreyoro.matching.domain.Staff;
import com.sangreyoro.matching.domain.StaffRole;
import com.sangreyoro.matching.exception.DuplicateReportException;
import com.sangreyoro.matching.exception.ModerationNotAllowedException;
import com.sangreyoro.matching.exception.OwnContentReportException;
import com.sangreyoro.matching.exception.ReportNotFoundException;
import com.sangreyoro.matching.exception.ReportValidationException;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * Business Layer service of UC4 "Report Inappropriate Content" (SRS 3.5).
 * <p>
 * CHAIN OF RESPONSIBILITY – role: <b>Client</b>. The service creates the report and gives it to the first handler
 * (UC4-S3); it does not know how many levels the chain has. When a moderator escalates, the report continues with
 * the successor of the handler that holds it (UC4-S6).
 * <p>
 * Privacy (UC4-S8): the reporter is told the outcome, the reported user is told about any action, and the
 * reporter's identity is never part of the message to the reported user.
 */
public class ReportService {
    private static final Logger LOG = Logger.getLogger(ReportService.class.getName());
    static final int MAX_COMMENT = 500;
    public static final List<Staff> DEMO_STAFF = List.of(
            new Staff("MOD-1", "Moderator Deniz", StaffRole.MODERATOR),
            new Staff("ADM-1", "Administrator Kerem", StaffRole.ADMIN));

    private final ReportRepository reports;
    private final ModerationActions actions;
    private final ReportHandler chain;
    private final Map<String, ReportHandler> handlersByName = new LinkedHashMap<>();
    private final Map<String, Staff> staff = new LinkedHashMap<>();
    private final NotificationRepository notifications;
    private final Clock clock;

    public ReportService(ReportRepository reports, ModerationActions actions, ReportHandler chain, List<Staff> staff,
                         NotificationRepository notifications, Clock clock) {
        this.reports = reports;
        this.actions = actions;
        this.chain = chain;
        this.notifications = notifications;
        this.clock = clock;
        for (ReportHandler h = chain; h != null; h = h.next()) handlersByName.put(h.name(), h);
        staff.forEach(s -> this.staff.put(s.id(), s));
    }

    /** UC4-S1…S4: validates the report, stores it as Open and passes it to the first handler of the chain. */
    public Report submit(String reporterId, String targetType, String targetId, String reason, String comment) {
        Map<String, String> errors = new LinkedHashMap<>();
        ReportReason r = ReportReason.parse(reason);
        if (r == null) errors.put("reason", "Select a reason.");                                   // UC4-E3
        String text = comment == null ? "" : comment.trim();
        if (text.length() > MAX_COMMENT) errors.put("comment", "The comment can have at most " + MAX_COMMENT + " characters.");
        ReportTarget type = ReportTarget.parse(targetType);
        if (type == null) errors.put("targetType", "Only profiles and events can be reported.");
        if (!errors.isEmpty()) throw new ReportValidationException(errors);

        String owner = actions.ownerOf(type, targetId)
                .orElseThrow(() -> new ReportNotFoundException((type == ReportTarget.PROFILE ? "Profile " : "Event ") + targetId));
        if (owner.equals(reporterId)) throw new OwnContentReportException();                     // UC4-E2

        Report report;
        synchronized (this) {
            boolean duplicate = reports.findAll().stream().anyMatch(o -> o.reporterId().equals(reporterId)
                    && o.concerns(type, targetId) && !o.status().isClosed());
            if (duplicate) throw new DuplicateReportException();                                  // UC4-E1
            report = new Report(reports.nextId(), reporterId, type, targetId, owner, r, text, clock.instant());
            report.log("Submitted: " + r.name().toLowerCase(Locale.ROOT).replace('_', ' ') + " (status Open).");
            reports.save(report);                                                                  // UC4-S3
        }
        chain.handle(report);                                                                      // UC4-S3 → S4…
        reports.save(report);
        if (report.status().isClosed()) notifyOutcome(report);                                    // resolved by the filter
        final Report done = report;
        LOG.info(() -> "UC4-S3 report " + done.id() + " on " + type + " " + targetId + " → " + done.status() + " (" + done.heldBy() + done.resolvedByText() + ")");
        return report;
    }

    /**
     * UC4-S5…S7: a moderator or administrator decides about a report in their own queue. ESCALATE passes the report
     * to the next handler of the chain; every other decision closes it and notifies the people concerned (UC4-S8).
     */
    public Report decide(String reportId, String staffId, String decision) {
        Staff who = Optional.ofNullable(staff.get(staffId == null ? "" : staffId))
                .orElseThrow(() -> new ModerationNotAllowedException("Only moderators and administrators can review reports."));
        ModerationDecision d = ModerationDecision.parse(decision);
        if (d == null) throw new ModerationNotAllowedException("Unknown decision: " + decision);
        synchronized (this) {
            Report r = reports.findById(reportId).orElseThrow(() -> new ReportNotFoundException("Report " + reportId));
            if (r.status().isClosed()) throw new ModerationNotAllowedException("This report has already been closed.");
            if (r.queue() != who.role().queue()) throw new ModerationNotAllowedException("This report is not in your queue.");
            if (!d.allowedFor(who.role())) throw new ModerationNotAllowedException(d.label() + " is not a decision for your role.");

            if (d == ModerationDecision.ESCALATE) {
                r.log(who.name() + ": escalated the report.");
                handlersByName.get(r.heldBy()).escalate(r);                                       // continue the chain
                reports.save(r);
                return r;
            }
            switch (d) {
                case HIDE_CONTENT, DELETE_CONTENT -> actions.hide(r.targetType(), r.targetId());
                case SUSPEND_ACCOUNT, BAN_ACCOUNT -> actions.blockAccount(r.reportedUserId());
                default -> { /* DISMISS: content stays visible (UC4-A2); WARN_USER: only the message below */ }
            }
            r.close(d, who.name(), clock.instant());                                               // UC4-S7
            r.log(who.name() + ": " + d.label().toLowerCase(Locale.ROOT) + " → report " + r.status().name().toLowerCase(Locale.ROOT) + ".");
            reports.save(r);
            notifyOutcome(r);                                                                       // UC4-S8
            return r;
        }
    }

    /** Reports waiting in the queue of this staff member, oldest first. */
    public List<Report> queueOf(String staffId) {
        Staff who = Optional.ofNullable(staff.get(staffId == null ? "" : staffId))
                .orElseThrow(() -> new ModerationNotAllowedException("Only moderators and administrators can review reports."));
        return reports.findAll().stream().filter(r -> r.queue() == who.role().queue() && !r.status().isClosed()).toList();
    }

    /** Reports sent by a student, newest first ("my reports"). */
    public List<Report> reportsBy(String reporterId) {
        List<Report> mine = new java.util.ArrayList<>(reports.findAll().stream().filter(r -> r.reporterId().equals(reporterId)).toList());
        java.util.Collections.reverse(mine);
        return mine;
    }

    public List<Staff> staff() {
        return List.copyOf(staff.values());
    }

    public String titleOf(Report r) {
        return actions.titleOf(r.targetType(), r.targetId());
    }

    public String textOf(Report r) {
        return actions.textOf(r.targetType(), r.targetId());
    }

    // ------------------------------------------------------------------ UC4-S8

    private void notifyOutcome(Report r) {
        String what = (r.targetType() == ReportTarget.PROFILE ? "the profile of " : "the event \"") + titleOf(r)
                + (r.targetType() == ReportTarget.EVENT ? "\"" : "");
        String outcome = r.decision() == ModerationDecision.DISMISS ? "no violation was found, the content stays visible"
                : r.decision().label().toLowerCase(Locale.ROOT);
        notify(r.reporterId(), "Your report about " + what + " was reviewed: " + outcome + ". Thank you for keeping the platform safe.", r);
        if (r.decision() != ModerationDecision.DISMISS) {                     // the reporter is never named here
            String yours = r.targetType() == ReportTarget.PROFILE ? "your profile" : "your event \"" + titleOf(r) + "\"";
            String msg = r.decision() == ModerationDecision.WARN_USER
                    ? "Warning: " + yours + " was reported for " + r.reason().name().toLowerCase(Locale.ROOT).replace('_', ' ')
                      + ". Please follow the community rules."
                    : "Moderation of " + yours + ": " + r.decision().label().toLowerCase(Locale.ROOT) + ". Please follow the community rules.";
            notify(r.reportedUserId(), msg, r);
        }
    }

    private void notify(String studentId, String message, Report r) {
        notifications.save(new Notification(notifications.nextId(), studentId, message, r.id(), clock.instant()));
    }
}
