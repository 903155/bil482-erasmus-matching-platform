package com.sangreyoro.matching.domain;

/**
 * Status of a report (UC4-S3, S7, A2, E4): OPEN while a moderator has to look at it, RESOLVED when an action was
 * taken, DISMISSED when there was no violation, PENDING when it waits for an administrator.
 */
public enum ReportStatus {
    OPEN, RESOLVED, DISMISSED, PENDING;

    public boolean isClosed() {
        return this == RESOLVED || this == DISMISSED;
    }
}
