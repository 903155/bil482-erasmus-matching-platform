package com.sangreyoro.matching.exception;

import java.util.Map;

/**
 * Base class of all business errors (UC1 and UC2). Each subclass carries the exception-flow id of the SRS
 * (e.g. UC1-E3, UC2-E1) so that logs and HTTP responses can be traced back to the requirements.
 */
public abstract class MatchingException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private final String flowId;

    protected MatchingException(String flowId, String message) {
        super(message);
        this.flowId = flowId;
    }

    public String flowId() {
        return flowId;
    }

    /** HTTP status used by the presentation layer. */
    public abstract int httpStatus();

    /** Extra data for the client (e.g. the invalid fields of UC1-E5). Empty by default. */
    public Map<String, Object> details() {
        return Map.of();
    }
}
