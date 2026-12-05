package com.sangreyoro.matching.business.event;

/**
 * Data entered by the organiser in UC3-S1, exactly as typed, so that validation (UC3-S2) can report every
 * invalid field at once (UC3-E1).
 *
 * @param startsAt  local date and time in the format of an HTML datetime-local input, e.g. "2026-12-20T18:00"
 * @param languages comma-separated, e.g. "turkish, english"
 */
public record EventForm(String title, String description, String category, String startsAt, String place,
                        String capacity, String languages) {
    static String text(String value) {
        return value == null ? "" : value.trim();
    }
}
