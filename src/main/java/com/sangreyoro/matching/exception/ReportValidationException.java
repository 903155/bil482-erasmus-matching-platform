package com.sangreyoro.matching.exception;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** UC4-E3: the report form is incomplete (no reason selected) or invalid; nothing is stored. */
public class ReportValidationException extends MatchingException {
    private static final long serialVersionUID = 1L;

    private final transient Map<String, String> fieldErrors;

    public ReportValidationException(Map<String, String> fieldErrors) {
        super("UC4-E3", "Please complete the report: " + String.join(", ", fieldErrors.values()));
        this.fieldErrors = Collections.unmodifiableMap(new LinkedHashMap<>(fieldErrors));
    }

    public Map<String, String> fieldErrors() { return fieldErrors; }

    @Override
    public int httpStatus() { return 422; }

    @Override
    public Map<String, Object> details() { return Map.of("fields", fieldErrors); }
}
