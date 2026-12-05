package com.sangreyoro.matching.business.event;

/** What happened to an event; each type is published to the observers of the event or of its category. */
public enum EventChangeType {
    /** UC3-S4: new event in a followed category or by a confirmed match. */
    EVENT_CREATED,
    /** UC3-S8: a participant joined (only the organiser is told). */
    PARTICIPANT_JOINED,
    /** UC3-A1: a participant left (only the organiser is told). */
    PARTICIPANT_LEFT,
    /** UC3-S9: the organiser changed the event. */
    EVENT_UPDATED,
    /** UC3-S9: the organiser cancelled the event. */
    EVENT_CANCELLED,
    /** UC3-E2: a place became free in a full event (only followers who are not participants are told). */
    PLACE_AVAILABLE
}
