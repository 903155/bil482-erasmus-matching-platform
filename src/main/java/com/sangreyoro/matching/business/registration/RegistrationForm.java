package com.sangreyoro.matching.business.registration;

/**
 * Data entered by the student in UC1-S5 (basic data) and UC1-S7 (profile), exactly as typed.
 * Values are kept as text so that validation (UC1-S8) can report every invalid field at once (UC1-E5)
 * instead of failing on the first parse error.
 * <p>
 * Lists are comma-separated; {@code learns} uses "language:level" pairs, e.g. "turkish:A2, english:C1".
 */
public record RegistrationForm(String type, String department, String homeUniversity, String hostUniversity,
                               String exchangePeriod, String speaks, String learns, String hobbies, String sports,
                               String availability, String descriptionLanguage, String description,
                               boolean matchingEnabled) {

    /** Returns the value or "" so that validation never has to check for null. */
    static String text(String value) {
        return value == null ? "" : value.trim();
    }
}
