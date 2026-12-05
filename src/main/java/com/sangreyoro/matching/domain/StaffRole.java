package com.sangreyoro.matching.domain;

/** Roles of the staff who review reports (UC4 secondary actors). */
public enum StaffRole {
    MODERATOR, ADMIN;

    public ReportQueue queue() {
        return this == MODERATOR ? ReportQueue.MODERATOR : ReportQueue.ADMIN;
    }
}
