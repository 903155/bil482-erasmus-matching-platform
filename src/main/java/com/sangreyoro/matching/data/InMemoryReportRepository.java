package com.sangreyoro.matching.data;

import com.sangreyoro.matching.domain.Report;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Thread-safe in-memory report store. Reports are never deleted (UC4-E4: "never discarded"). */
public class InMemoryReportRepository implements ReportRepository {
    private final Map<String, Report> reports = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    @Override
    public String nextId() {
        return "R-" + sequence.incrementAndGet();
    }

    @Override
    public void save(Report report) {
        reports.put(report.id(), report);
    }

    @Override
    public Optional<Report> findById(String id) {
        return Optional.ofNullable(reports.get(id));
    }

    @Override
    public List<Report> findAll() {
        List<Report> list = new ArrayList<>(reports.values());
        list.sort(Comparator.comparing(Report::createdAt).thenComparing(r -> Long.parseLong(r.id().substring(2))));
        return list;
    }
}
