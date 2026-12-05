package com.sangreyoro.matching.exception;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** UC3-E1: invalid event data. One message per invalid field; the event is not stored. */
public class EventValidationException extends MatchingException {
    private static final long serialVersionUID = 1L;

    private final transient Map<String, String> fieldErrors;

    public EventValidationException(Map<String, String> fieldErrors) {
        super("UC3-E1", "Please correct the highlighted event fields: " + String.join(", ", fieldErrors.keySet()) + ".");
        this.fieldErrors = Collections.unmodifiableMap(new LinkedHashMap<>(fieldErrors));
    }

    public Map<String, String> fieldErrors() { return fieldErrors; }

    @Override
    public int httpStatus() { return 422; }

    @Override
    public Map<String, Object> details() { return Map.of("fields", fieldErrors); }
}
