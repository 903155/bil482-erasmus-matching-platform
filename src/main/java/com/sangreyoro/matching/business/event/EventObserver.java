package com.sangreyoro.matching.business.event;

/**
 * OBSERVER pattern – role: Observer interface of UC3. Everything that must react to a change of an event
 * implements {@link #update}. It is a different interface from the MatchObserver of UC2 because the message
 * is different, but both deliver their messages to the same in-app notification panel (FR-3.4, FR-3.5).
 */
public interface EventObserver {
    void update(EventChange change);
}
