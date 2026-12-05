package com.sangreyoro.matching.domain;

import java.util.Locale;

/** Event categories of UC3-S1. Students can follow a category to hear about new events (UC3-A2). */
public enum EventCategory {
    CULTURAL("Cultural"), LANGUAGE("Language"), SPORTS("Sports"), SOCIAL("Social");

    private final String label;

    EventCategory(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Returns null for unknown values, so the caller can report a field error (UC3-E1). */
    public static EventCategory parse(String s) {
        try {
            return s == null ? null : valueOf(s.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
