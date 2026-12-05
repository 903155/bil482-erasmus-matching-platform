package com.sangreyoro.matching.data;

import com.sangreyoro.matching.domain.Event;
import com.sangreyoro.matching.domain.EventCategory;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Thread-safe in-memory event store. {@link #withDemoEvents(Clock)} adds three events in the next days, organised
 * by demo students, so the demo never starts with an empty list.
 */
public class InMemoryEventRepository implements EventRepository {
    private final Map<String, Event> events = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    public static InMemoryEventRepository withDemoEvents(Clock clock) {
        InMemoryEventRepository r = new InMemoryEventRepository();
        Instant today = clock.instant().truncatedTo(ChronoUnit.DAYS);
        Event cafe = new Event(r.nextId(), "L01", clock.instant(), "Turkish–Spanish language café",
                "Half an hour in Turkish, half an hour in Spanish. Tea is on us!", EventCategory.LANGUAGE,
                today.plus(Duration.ofDays(3)).plus(Duration.ofHours(16)), "Campus café, building A", 12, Set.of("turkish", "spanish"));
        cafe.addParticipant("E01");
        Event games = new Event(r.nextId(), "E02", clock.instant(), "Board games night",
                "Bring your favourite game or learn a new one.", EventCategory.SOCIAL,
                today.plus(Duration.ofDays(5)).plus(Duration.ofHours(17)), "Student centre, room 104", 8, Set.of("english"));
        Event football = new Event(r.nextId(), "L05", clock.instant(), "Friendly football match",
                "Erasmus vs locals – everybody is welcome, no experience needed.", EventCategory.SPORTS,
                today.plus(Duration.ofDays(6)).plus(Duration.ofHours(15)), "University football pitch", 2, Set.of("turkish", "english"));
        football.addParticipant("E06");
        football.addParticipant("L03");
        for (Event e : List.of(cafe, games, football)) r.save(e);
        return r;
    }

    @Override
    public String nextId() {
        return "EV-" + sequence.incrementAndGet();
    }

    @Override
    public void save(Event event) {
        events.put(event.id(), event);
    }

    @Override
    public Optional<Event> findById(String id) {
        return Optional.ofNullable(events.get(id));
    }

    @Override
    public List<Event> findAll() {
        return new ArrayList<>(events.values());
    }
}
