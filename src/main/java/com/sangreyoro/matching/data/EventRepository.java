package com.sangreyoro.matching.data;

import com.sangreyoro.matching.domain.Event;

import java.util.List;
import java.util.Optional;

/** Data Access Layer interface for the events of UC3 (UC3-S3). */
public interface EventRepository {
    String nextId();

    void save(Event event);

    Optional<Event> findById(String id);

    List<Event> findAll();
}
