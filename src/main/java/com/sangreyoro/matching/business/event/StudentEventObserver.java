package com.sangreyoro.matching.business.event;

import com.sangreyoro.matching.data.NotificationRepository;
import com.sangreyoro.matching.domain.Event;
import com.sangreyoro.matching.domain.Notification;

import java.time.Clock;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;

/**
 * OBSERVER pattern – role: ConcreteObserver. One object per interested student. It decides whether its
 * student must hear about a change and writes the message to the in-app notification panel (UC3-S10).
 * Notifications are stored, so a student who is offline sees them the next time (UC3-E5, NFR-R.4).
 * <p>
 * Rules: nobody is notified about their own action; joins and leaves are only for the organiser (UC3-S8,
 * UC3-A1); a free place is only for followers who are not participants yet (UC3-E2).
 * Two observers are equal when they belong to the same student, so a student is never attached twice.
 */
public class StudentEventObserver implements EventObserver {
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.ENGLISH);

    private final String studentId;
    private final NotificationRepository notifications;
    private final Clock clock;

    public StudentEventObserver(String studentId, NotificationRepository notifications, Clock clock) {
        this.studentId = studentId;
        this.notifications = notifications;
        this.clock = clock;
    }

    @Override
    public void update(EventChange c) {
        if (studentId.equals(c.actorId())) return;
        Event e = c.event();
        boolean organiser = studentId.equals(e.organiserId());
        String message = switch (c.type()) {
            case EVENT_CREATED -> "New " + e.category().label().toLowerCase(Locale.ROOT) + " event by " + c.actorName()
                    + ": \"" + e.title() + "\" on " + when(e) + ".";
            case PARTICIPANT_JOINED -> organiser ? c.actorName() + " joined your event \"" + e.title() + "\" ("
                    + e.participants().size() + "/" + e.capacity() + ")." : null;
            case PARTICIPANT_LEFT -> organiser ? c.actorName() + " left your event \"" + e.title() + "\"." : null;
            case EVENT_UPDATED -> "\"" + e.title() + "\" was updated: " + when(e) + ", " + e.place() + ".";
            case EVENT_CANCELLED -> "\"" + e.title() + "\" has been cancelled by the organiser.";
            case PLACE_AVAILABLE -> e.isParticipant(studentId) || organiser ? null
                    : "A place is free again in \"" + e.title() + "\". Join now!";
        };
        if (message != null) {
            notifications.save(new Notification(notifications.nextId(), studentId, message, e.id(), clock.instant()));
        }
    }

    private String when(Event e) {
        ZoneId zone = clock.getZone();
        return WHEN.format(e.startsAt().atZone(zone));
    }

    public String studentId() {
        return studentId;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof StudentEventObserver s && s.studentId.equals(studentId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(studentId);
    }

    @Override
    public String toString() {
        return "StudentEventObserver(" + studentId + ")";
    }
}
