package com.sangreyoro.matching.exception;

/**
 * Data validation rule DV-10: the student is not allowed to do this with the event (e.g. only the organiser
 * can edit or cancel it, and only a participant can leave it).
 */
public class InvalidEventActionException extends MatchingException {
    private static final long serialVersionUID = 1L;

    public InvalidEventActionException(String message) {
        super("DV-10", message);
    }

    @Override
    public int httpStatus() { return 403; }
}
