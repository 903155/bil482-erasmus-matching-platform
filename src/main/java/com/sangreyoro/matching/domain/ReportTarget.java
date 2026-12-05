package com.sangreyoro.matching.domain;

import java.util.Locale;

/** What can be reported (UC4 preconditions): a student profile or an event. */
public enum ReportTarget {
    PROFILE, EVENT;

    public static ReportTarget parse(String s) {
        try {
            return s == null ? null : valueOf(s.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
