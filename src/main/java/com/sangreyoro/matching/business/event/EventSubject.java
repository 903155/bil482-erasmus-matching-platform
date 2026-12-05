package com.sangreyoro.matching.business.event;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * ============================================================================================
 * DESIGN PATTERN: OBSERVER (behavioral) – role: Subject       [UC3-S3, S4, S7, S8, S9, A1, A2]
 * --------------------------------------------------------------------------------------------
 * Intent:      define a one-to-many dependency between an event (or an event category) and the
 *              students interested in it, so that every change is sent to all of them automatically.
 * Motivation:  one change of an event concerns a different and changing group of people: the
 *              organiser, the participants, students who only follow the event (UC3-E2) and students
 *              who follow the category (UC3-A2). If EventService looked these people up and wrote each
 *              notification itself, every new kind of subscriber or channel would change the service.
 * Structure:   EventService keeps one EventSubject per event and one per category. Students are
 *              attached as {@link StudentEventObserver}s when they create, join or follow, and detached
 *              when they leave (UC3-A1) or unfollow. EventService only calls {@link #notifyObservers}.
 * Improvement: EventService does not know who receives a change nor how it is delivered.
 * Metrics:     - adding a delivery channel (e.g. e-mail) = 1 new EventObserver class + 1 attach();
 *                lines changed in EventService = 0;
 *              - fault isolation: an exception in one observer never stops the others, so the in-app
 *                notification is never lost (UC3-E5, test UC3-T08).
 * ============================================================================================
 */
public class EventSubject {
    private static final Logger LOG = Logger.getLogger(EventSubject.class.getName());

    /** CopyOnWriteArrayList: students can join or leave while another thread is notifying. */
    private final List<EventObserver> observers = new CopyOnWriteArrayList<>();
    private final String name;

    public EventSubject(String name) {
        this.name = name;
    }

    /** attach(): ignored if the same observer (same student) is already attached. */
    public void attach(EventObserver o) {
        if (o != null && !observers.contains(o)) observers.add(o);
    }

    public void detach(EventObserver o) {
        observers.remove(o);
    }

    public boolean isAttached(EventObserver o) {
        return observers.contains(o);
    }

    public int observerCount() {
        return observers.size();
    }

    public List<EventObserver> observers() {
        return List.copyOf(observers);
    }

    /** notify(): calls update() on every observer; one failing observer is logged and skipped (UC3-E5). */
    public void notifyObservers(EventChange change) {
        for (EventObserver o : observers) {
            try {
                o.update(change);
            } catch (RuntimeException e) {
                LOG.log(Level.SEVERE, "UC3-E5 observer " + o + " of " + name + " failed for " + change.type(), e);
            }
        }
    }
}
