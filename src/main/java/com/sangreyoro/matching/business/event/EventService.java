package com.sangreyoro.matching.business.event;

import com.sangreyoro.matching.data.EventRepository;
import com.sangreyoro.matching.data.MatchRepository;
import com.sangreyoro.matching.data.NotificationRepository;
import com.sangreyoro.matching.data.UserRepository;
import com.sangreyoro.matching.domain.Event;
import com.sangreyoro.matching.domain.EventCategory;
import com.sangreyoro.matching.domain.EventStatus;
import com.sangreyoro.matching.domain.MatchRequest;
import com.sangreyoro.matching.domain.MatchStatus;
import com.sangreyoro.matching.domain.Student;
import com.sangreyoro.matching.exception.AlreadyJoinedException;
import com.sangreyoro.matching.exception.EventFullException;
import com.sangreyoro.matching.exception.EventNotFoundException;
import com.sangreyoro.matching.exception.EventNotJoinableException;
import com.sangreyoro.matching.exception.EventValidationException;
import com.sangreyoro.matching.exception.InvalidEventActionException;
import com.sangreyoro.matching.exception.StudentNotFoundException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * Business Layer service of UC3 "Create/Join Event &amp; Get Notified" (SRS 3.4).
 * <p>
 * OBSERVER pattern – the service owns one {@link EventSubject} per event and one per category and is the only
 * class that attaches, detaches and notifies. It never writes a notification itself and does not know how
 * observers deliver them (SRS: "EventService as subject, users as observers").
 * <p>
 * Changes of an event are serialised with one lock, so two students cannot both take the last place.
 * Dependencies are injected through the constructor, so tests use a movable clock and extra observers.
 */
public final class EventService {
    private static final Logger LOG = Logger.getLogger(EventService.class.getName());
    static final int MAX_TITLE = 80, MAX_DESCRIPTION = 1000, MAX_CAPACITY = 500;

    private final EventRepository events;
    private final UserRepository users;
    private final MatchRepository matches;
    private final NotificationRepository notifications;
    private final Clock clock;
    private final Map<String, EventSubject> eventSubjects = new ConcurrentHashMap<>();
    private final Map<EventCategory, EventSubject> categorySubjects = new EnumMap<>(EventCategory.class);

    public EventService(EventRepository events, UserRepository users, MatchRepository matches,
                        NotificationRepository notifications, Clock clock) {
        this.events = events;
        this.users = users;
        this.matches = matches;
        this.notifications = notifications;
        this.clock = clock;
        for (EventCategory c : EventCategory.values()) categorySubjects.put(c, new EventSubject("category " + c));
        // Events that already exist (demo data): organiser and participants observe them.
        for (Event e : events.findAll()) {
            EventSubject s = subject(e.id());
            s.attach(observer(e.organiserId()));
            e.participants().forEach(p -> s.attach(observer(p)));
        }
    }

    // ------------------------------------------------------------------ organiser (UC3-S1…S4, S9)

    /** UC3-S1…S4: validates and stores the event, attaches the organiser and tells the interested students. */
    public Event create(String organiserId, EventForm form) {
        Student organiser = requireStudent(organiserId);
        Valid v = validate(form, 0);
        Event e;
        synchronized (this) {
            e = new Event(events.nextId(), organiserId, clock.instant(), v.title, v.description, v.category, v.startsAt,
                    v.place, v.capacity, v.languages);
            events.save(e);
            subject(e.id()).attach(observer(organiserId));                               // UC3-S3
        }
        EventChange change = new EventChange(EventChangeType.EVENT_CREATED, e, organiserId, organiser.name());
        categorySubjects.get(e.category()).notifyObservers(change);                     // UC3-S4, UC3-A2
        for (String matchId : confirmedMatchesOf(organiserId)) {                         // UC3-S4: confirmed matches
            StudentEventObserver o = observer(matchId);
            if (!categorySubjects.get(e.category()).isAttached(o)) o.update(change);   // never twice
        }
        LOG.info(() -> "UC3-S3 created " + e + " by " + organiserId);
        return e;
    }

    /** UC3-S9: only the organiser can edit; every observer of the event is notified. */
    public Event update(String eventId, String organiserId, EventForm form) {
        Event e;
        synchronized (this) {
            e = requireEvent(eventId);
            requireOrganiser(e, organiserId);
            requireOpen(e);
            Valid v = validate(form, e.participants().size());
            e.edit(v.title, v.description, v.category, v.startsAt, v.place, v.capacity, v.languages);
            events.save(e);
        }
        subject(eventId).notifyObservers(new EventChange(EventChangeType.EVENT_UPDATED, e, organiserId, name(organiserId)));
        return e;
    }

    /** UC3-S9: cancels the event and notifies every observer. */
    public Event cancel(String eventId, String organiserId) {
        Event e;
        synchronized (this) {
            e = requireEvent(eventId);
            requireOrganiser(e, organiserId);
            requireOpen(e);
            e.cancel();
            events.save(e);
        }
        subject(eventId).notifyObservers(new EventChange(EventChangeType.EVENT_CANCELLED, e, organiserId, name(organiserId)));
        LOG.info(() -> "UC3-S9 cancelled " + e);
        return e;
    }

    // ------------------------------------------------------------------ participant (UC3-S5…S8, A1)

    /** UC3-S6…S8: joins the event (if possible), attaches the participant and notifies the organiser. */
    public Event join(String eventId, String studentId) {
        Student s = requireStudent(studentId);
        Event e;
        synchronized (this) {
            e = requireEvent(eventId);
            requireOpen(e);                                                               // UC3-E4
            if (e.organiserId().equals(studentId)) throw new InvalidEventActionException("You are the organiser of this event.");
            if (e.isParticipant(studentId)) throw new AlreadyJoinedException(e.title()); // UC3-E3
            if (e.isFull()) throw new EventFullException(e.title());                    // UC3-E2
            e.addParticipant(studentId);
            events.save(e);
            subject(eventId).attach(observer(studentId));                                // UC3-S7
        }
        subject(eventId).notifyObservers(new EventChange(EventChangeType.PARTICIPANT_JOINED, e, studentId, s.name()));   // UC3-S8
        return e;
    }

    /** UC3-A1: leaves the event, detaches the participant and notifies the organiser (and waiting followers). */
    public Event leave(String eventId, String studentId) {
        Student s = requireStudent(studentId);
        Event e;
        boolean wasFull;
        synchronized (this) {
            e = requireEvent(eventId);
            requireOpen(e);
            if (!e.isParticipant(studentId)) throw new InvalidEventActionException("You are not a participant of this event.");
            wasFull = e.isFull();
            e.removeParticipant(studentId);
            events.save(e);
            subject(eventId).detach(observer(studentId));
        }
        EventSubject subject = subject(eventId);
        subject.notifyObservers(new EventChange(EventChangeType.PARTICIPANT_LEFT, e, studentId, s.name()));
        if (wasFull) subject.notifyObservers(new EventChange(EventChangeType.PLACE_AVAILABLE, e, studentId, s.name()));   // UC3-E2
        return e;
    }

    /** UC3-E2: follows an event without joining it, e.g. to hear when a place becomes free. */
    public Event follow(String eventId, String studentId) {
        requireStudent(studentId);
        Event e = requireEvent(eventId);
        requireOpen(e);
        subject(eventId).attach(observer(studentId));
        return e;
    }

    public void unfollow(String eventId, String studentId) {
        Event e = requireEvent(eventId);
        if (e.isParticipant(studentId) || e.organiserId().equals(studentId))
            throw new InvalidEventActionException("Participants and organisers always follow their events.");
        subject(eventId).detach(observer(studentId));
    }

    /** UC3-A2: follows a category to hear about every new event in it. */
    public void followCategory(String studentId, EventCategory category) {
        requireStudent(studentId);
        categorySubjects.get(category).attach(observer(studentId));
    }

    public void unfollowCategory(String studentId, EventCategory category) {
        categorySubjects.get(category).detach(observer(studentId));
    }

    // ------------------------------------------------------------------ queries (UC3-S5)

    /** UC3-S5: active events that have not started, filtered by category and language, soonest first. */
    public List<Event> search(EventCategory category, String language) {
        Instant now = clock.instant();
        String lang = language == null ? "" : language.trim().toLowerCase(Locale.ROOT);
        List<Event> out = new ArrayList<>();
        for (Event e : events.findAll()) {
            if (e.status() != EventStatus.ACTIVE || e.hasStarted(now)) continue;
            if (category != null && e.category() != category) continue;
            if (!lang.isEmpty() && !e.languages().contains(lang)) continue;
            out.add(e);
        }
        out.sort(Comparator.comparing(Event::startsAt));
        return out;
    }

    public boolean isFollowing(String eventId, String studentId) {
        return subject(eventId).isAttached(observer(studentId));
    }

    public Set<EventCategory> followedCategories(String studentId) {
        Set<EventCategory> out = new LinkedHashSet<>();
        categorySubjects.forEach((c, s) -> { if (s.isAttached(observer(studentId))) out.add(c); });
        return out;
    }

    public Event requireEvent(String id) {
        return events.findById(id).orElseThrow(() -> new EventNotFoundException(id));
    }

    /** The subject of one event (used by the tests to attach extra observers). */
    public EventSubject subject(String eventId) {
        return eventSubjects.computeIfAbsent(eventId, id -> new EventSubject("event " + id));
    }

    public EventSubject categorySubject(EventCategory category) {
        return categorySubjects.get(category);
    }

    // ------------------------------------------------------------------ helpers

    private record Valid(String title, String description, EventCategory category, Instant startsAt, String place,
                         int capacity, Set<String> languages) {
    }

    /** UC3-S2: date in the future, capacity &gt; 0 (and not below the current participants), required fields. */
    private Valid validate(EventForm f, int participants) {
        Map<String, String> errors = new LinkedHashMap<>();
        String title = EventForm.text(f.title());
        if (title.isEmpty()) errors.put("title", "The title is required.");
        else if (title.length() > MAX_TITLE) errors.put("title", "The title can have at most " + MAX_TITLE + " characters.");
        EventCategory category = EventCategory.parse(f.category());
        if (category == null) errors.put("category", "Choose a category: cultural, language, sports or social.");
        Instant startsAt = null;
        try {
            startsAt = LocalDateTime.parse(EventForm.text(f.startsAt())).atZone(clock.getZone()).toInstant();
            if (!startsAt.isAfter(clock.instant())) errors.put("startsAt", "The date must be in the future.");
        } catch (DateTimeParseException e) {
            errors.put("startsAt", "Enter the date and time of the event.");
        }
        String place = EventForm.text(f.place());
        if (place.isEmpty()) errors.put("place", "The place is required.");
        int capacity = 0;
        try {
            capacity = Integer.parseInt(EventForm.text(f.capacity()));
            if (capacity <= 0 || capacity > MAX_CAPACITY) errors.put("capacity", "The capacity must be between 1 and " + MAX_CAPACITY + ".");
            else if (capacity < participants) errors.put("capacity", "The event already has " + participants + " participants.");
        } catch (NumberFormatException e) {
            errors.put("capacity", "The capacity must be a number.");
        }
        Set<String> languages = new LinkedHashSet<>();
        for (String l : EventForm.text(f.languages()).split(",")) if (!l.isBlank()) languages.add(l.trim().toLowerCase(Locale.ROOT));
        if (languages.isEmpty()) errors.put("languages", "Add at least one language that will be spoken.");
        String description = EventForm.text(f.description());
        if (description.length() > MAX_DESCRIPTION) errors.put("description", "The description can have at most " + MAX_DESCRIPTION + " characters.");
        if (!errors.isEmpty()) throw new EventValidationException(errors);
        return new Valid(title, description, category, startsAt, place, capacity, languages);
    }

    private void requireOpen(Event e) {
        if (e.status() == EventStatus.CANCELLED) throw new EventNotJoinableException(e.title(), "has been cancelled");
        if (e.status() == EventStatus.HIDDEN) throw new EventNotJoinableException(e.title(), "is no longer available");
        if (e.hasStarted(clock.instant())) throw new EventNotJoinableException(e.title(), "has already started");
    }

    private static void requireOrganiser(Event e, String studentId) {
        if (!e.organiserId().equals(studentId)) throw new InvalidEventActionException("Only the organiser can change this event.");
    }

    private Student requireStudent(String id) {
        return users.findById(id).orElseThrow(() -> new StudentNotFoundException(id));
    }

    private String name(String id) {
        return users.findById(id).map(Student::name).orElse(id);
    }

    private List<String> confirmedMatchesOf(String studentId) {
        List<String> out = new ArrayList<>();
        for (MatchRequest r : matches.findByStudent(studentId)) {
            if (r.status() == MatchStatus.CONFIRMED) out.add(r.requesterId().equals(studentId) ? r.candidateId() : r.requesterId());
        }
        return out;
    }

    private StudentEventObserver observer(String studentId) {
        return new StudentEventObserver(studentId, notifications, clock);
    }
}
