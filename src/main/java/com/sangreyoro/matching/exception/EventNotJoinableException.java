package com.sangreyoro.matching.exception;

/** UC3-E4: the event was cancelled or has already started, so it cannot be joined or changed. */
public class EventNotJoinableException extends MatchingException {
    private static final long serialVersionUID = 1L;

    public EventNotJoinableException(String eventTitle, String status) {
        super("UC3-E4", "\"" + eventTitle + "\" " + status + ".");
    }

    @Override
    public int httpStatus() { return 409; }
}
