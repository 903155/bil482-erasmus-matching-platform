package com.sangreyoro.matching.exception;

/** UC3-E2: the capacity of the event has been reached; the student can follow it to hear about free places. */
public class EventFullException extends MatchingException {
    private static final long serialVersionUID = 1L;

    public EventFullException(String eventTitle) {
        super("UC3-E2", "\"" + eventTitle + "\" is full. You can follow it to be notified when a place becomes free.");
    }

    @Override
    public int httpStatus() { return 409; }
}
