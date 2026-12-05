package com.sangreyoro.matching.exception;

/** Data validation rule DV-09: the event id does not exist. */
public class EventNotFoundException extends MatchingException {
    private static final long serialVersionUID = 1L;

    public EventNotFoundException(String eventId) {
        super("DV-09", "Event not found: " + eventId);
    }

    @Override
    public int httpStatus() { return 404; }
}
