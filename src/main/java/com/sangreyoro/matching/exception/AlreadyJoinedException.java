package com.sangreyoro.matching.exception;

/** UC3-E3: the student is already a participant of the event. */
public class AlreadyJoinedException extends MatchingException {
    private static final long serialVersionUID = 1L;

    public AlreadyJoinedException(String eventTitle) {
        super("UC3-E3", "You are already a participant of \"" + eventTitle + "\".");
    }

    @Override
    public int httpStatus() { return 409; }
}
