package com.sangreyoro.matching.domain;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Social, cultural, language or sports event organised by a student (UC3). Mutable: participants join and
 * leave and the organiser can edit or cancel it. All changes go through EventService, which serialises them.
 */
public final class Event {
    private final String id;
    private final String organiserId;
    private final Instant createdAt;
    private String title;
    private String description;
    private EventCategory category;
    private Instant startsAt;
    private String place;
    private int capacity;
    private Set<String> languages;
    private EventStatus status = EventStatus.ACTIVE;
    private final Set<String> participants = new LinkedHashSet<>();

    public Event(String id, String organiserId, Instant createdAt, String title, String description, EventCategory category,
                 Instant startsAt, String place, int capacity, Set<String> languages) {
        this.id = id;
        this.organiserId = organiserId;
        this.createdAt = createdAt;
        edit(title, description, category, startsAt, place, capacity, languages);
    }

    /** UC3-S9: the organiser changes the event data. */
    public void edit(String title, String description, EventCategory category, Instant startsAt, String place, int capacity,
                     Set<String> languages) {
        this.title = title;
        this.description = description;
        this.category = category;
        this.startsAt = startsAt;
        this.place = place;
        this.capacity = capacity;
        this.languages = new LinkedHashSet<>(languages);
    }

    public void cancel() { status = EventStatus.CANCELLED; }
    public void hide() { status = EventStatus.HIDDEN; }
    public boolean addParticipant(String studentId) { return participants.add(studentId); }
    public boolean removeParticipant(String studentId) { return participants.remove(studentId); }

    public boolean isFull() { return participants.size() >= capacity; }
    public boolean hasStarted(Instant now) { return !now.isBefore(startsAt); }
    public boolean isParticipant(String studentId) { return participants.contains(studentId); }
    public int freePlaces() { return Math.max(0, capacity - participants.size()); }

    public String id() { return id; }
    public String organiserId() { return organiserId; }
    public Instant createdAt() { return createdAt; }
    public String title() { return title; }
    public String description() { return description; }
    public EventCategory category() { return category; }
    public Instant startsAt() { return startsAt; }
    public String place() { return place; }
    public int capacity() { return capacity; }
    public Set<String> languages() { return Collections.unmodifiableSet(languages); }
    public EventStatus status() { return status; }
    public Set<String> participants() { return Collections.unmodifiableSet(new LinkedHashSet<>(participants)); }

    @Override
    public String toString() {
        return title + " (" + id + ")";
    }
}
