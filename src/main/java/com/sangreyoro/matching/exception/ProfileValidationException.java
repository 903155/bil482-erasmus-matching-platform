package com.sangreyoro.matching.exception;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * UC1-E5: required profile data is missing or invalid. Carries one message per invalid field so the user
 * interface can highlight the fields while keeping everything the student already entered.
 */
public class ProfileValidationException extends MatchingException {
    private static final long serialVersionUID = 1L;

    private final transient Map<String, String> fieldErrors;

    public ProfileValidationException(Map<String, String> fieldErrors) {
        super("UC1-E5", "Please correct the highlighted fields: " + String.join(", ", fieldErrors.keySet()) + ".");
        this.fieldErrors = Collections.unmodifiableMap(new LinkedHashMap<>(fieldErrors));
    }

    public Map<String, String> fieldErrors() { return fieldErrors; }

    @Override
    public int httpStatus() { return 422; }

    @Override
    public Map<String, Object> details() {
        return Map.of("fields", fieldErrors);
    }
}
