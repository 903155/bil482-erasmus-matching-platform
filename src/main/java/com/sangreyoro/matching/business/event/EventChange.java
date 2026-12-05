package com.sangreyoro.matching.business.event;

import com.sangreyoro.matching.domain.Event;

/**
 * Message passed from the Subject to the Observers: what happened, to which event, and who did it.
 *
 * @param actorId   the student who caused the change; observers never notify the actor about their own action
 * @param actorName name used in the message (e.g. "Emre joined …")
 */
public record EventChange(EventChangeType type, Event event, String actorId, String actorName) {
}
