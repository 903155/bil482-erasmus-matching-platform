package com.sangreyoro.matching.data;

import com.sangreyoro.matching.domain.Report;

import java.util.List;
import java.util.Optional;

/** Data Access Layer interface for the reports of UC4 (UC4-S3). */
public interface ReportRepository {
    String nextId();

    void save(Report report);

    Optional<Report> findById(String id);

    /** Oldest first, so queues are worked in order of arrival. */
    List<Report> findAll();
}
