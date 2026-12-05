package com.sangreyoro.matching.exception;

/**
 * Data validation rule DV-12: this staff member cannot take this decision (unknown staff id, report in another
 * queue, decision of another role, or report already closed).
 */
public class ModerationNotAllowedException extends MatchingException {
    private static final long serialVersionUID = 1L;

    public ModerationNotAllowedException(String message) {
        super("DV-12", message);
    }

    @Override
    public int httpStatus() { return 403; }
}
