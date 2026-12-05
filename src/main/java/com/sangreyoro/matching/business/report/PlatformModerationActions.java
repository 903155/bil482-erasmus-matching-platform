package com.sangreyoro.matching.business.report;

import com.sangreyoro.matching.data.EventRepository;
import com.sangreyoro.matching.data.UserRepository;
import com.sangreyoro.matching.domain.Event;
import com.sangreyoro.matching.domain.ReportTarget;
import com.sangreyoro.matching.domain.Student;

import java.util.Optional;

/** {@link ModerationActions} on the real repositories of UC1–UC3. */
public class PlatformModerationActions implements ModerationActions {
    private final UserRepository users;
    private final EventRepository events;

    public PlatformModerationActions(UserRepository users, EventRepository events) {
        this.users = users;
        this.events = events;
    }

    @Override
    public Optional<String> ownerOf(ReportTarget type, String id) {
        return type == ReportTarget.PROFILE ? users.findById(id).map(Student::id) : events.findById(id).map(Event::organiserId);
    }

    @Override
    public String titleOf(ReportTarget type, String id) {
        return type == ReportTarget.PROFILE ? users.findById(id).map(Student::name).orElse(id)
                : events.findById(id).map(Event::title).orElse(id);
    }

    @Override
    public String textOf(ReportTarget type, String id) {
        return type == ReportTarget.PROFILE ? users.findById(id).map(s -> s.name() + " " + s.description()).orElse("")
                : events.findById(id).map(e -> e.title() + " " + e.description() + " " + e.place()).orElse("");
    }

    @Override
    public void hide(ReportTarget type, String id) {
        if (type == ReportTarget.PROFILE) {
            users.findById(id).ifPresent(s -> users.save(s.withMatchingEnabled(false)));
        } else {
            events.findById(id).ifPresent(e -> { e.hide(); events.save(e); });
        }
    }

    @Override
    public void blockAccount(String userId) {
        users.findById(userId).ifPresent(s -> users.save(s.withMatchingEnabled(false)));
    }
}
