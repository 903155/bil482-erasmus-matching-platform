package com.sangreyoro.matching.domain;

import java.util.Locale;

/** Reasons offered in the report form (UC4-S1). */
public enum ReportReason {
    SPAM, HARASSMENT, OFFENSIVE_LANGUAGE, FAKE_PROFILE, OTHER;

    /** Returns null for missing or unknown values, so the caller can report UC4-E3. */
    public static ReportReason parse(String s) {
        try {
            return s == null || s.isBlank() ? null : valueOf(s.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
