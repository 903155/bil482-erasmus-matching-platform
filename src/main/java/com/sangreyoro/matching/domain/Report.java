package com.sangreyoro.matching.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Report of inappropriate content (UC4). It travels along the moderation chain; every handler writes one line
 * in the trail, so moderators and the test report can see exactly which handler did what (UC4-S7).
 */
public final class Report {
    private final String id;
    private final String reporterId;
    private final ReportTarget targetType;
    private final String targetId;
    private final String reportedUserId;
    private final ReportReason reason;
    private final String comment;
    private final Instant createdAt;
    private ReportStatus status = ReportStatus.OPEN;
    private ReportQueue queue = ReportQueue.NONE;
    private String heldBy = "";
    private ModerationDecision decision;
    private String resolvedBy;
    private Instant resolvedAt;
    private final List<String> trail = new ArrayList<>();

    public Report(String id, String reporterId, ReportTarget targetType, String targetId, String reportedUserId,
                  ReportReason reason, String comment, Instant createdAt) {
        this.id = id;
        this.reporterId = reporterId;
        this.targetType = targetType;
        this.targetId = targetId;
        this.reportedUserId = reportedUserId;
        this.reason = reason;
        this.comment = comment;
        this.createdAt = createdAt;
    }

    /** A handler keeps the report in its queue until a person decides (UC4-S5, S6, E4). */
    public void placeIn(ReportQueue queue, ReportStatus status, String handler) {
        this.queue = queue;
        this.status = status;
        this.heldBy = handler;
    }

    /** UC4-S7: records the decision, who took it and when, and sets the final status. */
    public void close(ModerationDecision decision, String by, Instant when) {
        this.decision = decision;
        this.status = decision == ModerationDecision.DISMISS ? ReportStatus.DISMISSED : ReportStatus.RESOLVED;
        this.queue = ReportQueue.NONE;
        this.resolvedBy = by;
        this.resolvedAt = when;
    }

    public void log(String line) { trail.add(line); }

    public boolean concerns(ReportTarget type, String id) { return targetType == type && targetId.equals(id); }

    public String id() { return id; }
    public String reporterId() { return reporterId; }
    public ReportTarget targetType() { return targetType; }
    public String targetId() { return targetId; }
    public String reportedUserId() { return reportedUserId; }
    public ReportReason reason() { return reason; }
    public String comment() { return comment; }
    public Instant createdAt() { return createdAt; }
    public ReportStatus status() { return status; }
    public ReportQueue queue() { return queue; }
    public String heldBy() { return heldBy; }
    public ModerationDecision decision() { return decision; }
    public String resolvedBy() { return resolvedBy; }
    public Instant resolvedAt() { return resolvedAt; }
    /** ", resolved by X" when closed, for log lines. */
    public String resolvedByText() { return resolvedBy == null ? "" : ", resolved by " + resolvedBy; }
    public List<String> trail() { return Collections.unmodifiableList(new ArrayList<>(trail)); }
}
