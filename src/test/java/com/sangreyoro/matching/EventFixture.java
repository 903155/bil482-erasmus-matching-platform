package com.sangreyoro.matching;

import com.sangreyoro.matching.business.event.EventForm;
import com.sangreyoro.matching.business.event.EventService;
import com.sangreyoro.matching.data.InMemoryEventRepository;
import com.sangreyoro.matching.domain.Notification;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Builds the UC3 object graph for tests on top of the UC2 {@link Fixture} (same students, matches and notification
 * panel). The clock starts on 5 Dec 2026 10:00 UTC and can be moved forward to test UC3-E4 "event started".
 */
final class EventFixture {
    final Fixture uc2 = new Fixture();
    final InMemoryEventRepository events = new InMemoryEventRepository();
    final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-12-05T10:00:00Z"));
    final Clock clock = new Clock() {
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now.get(); }
    };
    final EventService service = new EventService(events, uc2.users, uc2.matches, uc2.notifications, clock);

    /** A valid event on 20 Dec 2026 at 18:00 with the given capacity. */
    static EventForm form(String title, String category, int capacity) {
        return new EventForm(title, "Bring a friend!", category, "2026-12-20T18:00", "Campus café", String.valueOf(capacity),
                "turkish, english");
    }

    List<String> messages(String studentId) {
        return uc2.notifications.findByStudent(studentId).stream().map(Notification::message).toList();
    }
}
