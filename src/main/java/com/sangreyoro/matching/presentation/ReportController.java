package com.sangreyoro.matching.presentation;

import com.sangreyoro.matching.business.report.ReportService;
import com.sangreyoro.matching.data.UserRepository;
import com.sangreyoro.matching.domain.Report;
import com.sangreyoro.matching.domain.Staff;
import com.sangreyoro.matching.domain.Student;
import com.sangreyoro.matching.exception.MatchingException;
import com.sangreyoro.matching.util.Json;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Presentation Layer – JSON API of UC4 "Report Inappropriate Content" (context /api/reports).
 * <pre>
 * POST /api/reports              reporterId, targetType, targetId, reason, comment → 201 report (UC4-S1…S4)
 * GET  /api/reports/mine?studentId                                                  → my reports (UC4-S8)
 * GET  /api/reports/staff                                                           → moderators and administrators
 * GET  /api/reports/queue?staffId                                                   → reports in that person's queue
 * POST /api/reports/{id}/decide  staffId, decision                                  → report after the decision (UC4-S5…S7)
 * </pre>
 * The reporter's identity is only shown to the reporter and to staff, never to the reported user (UC4-S8).
 */
public class ReportController implements HttpHandler {
    private static final Logger LOG = Logger.getLogger(ReportController.class.getName());
    private static final Pattern DECIDE = Pattern.compile("^/api/reports/(R-[0-9]+)/decide$");

    private final ReportService service;
    private final UserRepository users;

    public ReportController(ReportService service, UserRepository users) {
        this.service = service;
        this.users = users;
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        String method = ex.getRequestMethod();
        try {
            Matcher m;
            if (method.equals("POST") && (path.equals("/api/reports") || path.equals("/api/reports/"))) {
                Map<String, String> f = HttpExchangeHelper.form(ex);
                Report r = service.submit(required(f, "reporterId"), f.get("targetType"), required(f, "targetId"), f.get("reason"), f.get("comment"));
                HttpExchangeHelper.json(ex, 201, Json.write(view(r, false)));
            } else if (method.equals("GET") && path.equals("/api/reports/mine")) {
                List<Object> out = new ArrayList<>();
                for (Report r : service.reportsBy(required(HttpExchangeHelper.query(ex), "studentId"))) out.add(view(r, false));
                HttpExchangeHelper.json(ex, 200, Json.write(out));
            } else if (method.equals("GET") && path.equals("/api/reports/staff")) {
                List<Object> out = new ArrayList<>();
                for (Staff s : service.staff()) out.add(Map.of("id", s.id(), "name", s.name(), "role", s.role().name()));
                HttpExchangeHelper.json(ex, 200, Json.write(out));
            } else if (method.equals("GET") && path.equals("/api/reports/queue")) {
                List<Object> out = new ArrayList<>();
                for (Report r : service.queueOf(HttpExchangeHelper.query(ex).get("staffId"))) out.add(view(r, true));
                HttpExchangeHelper.json(ex, 200, Json.write(out));
            } else if (method.equals("POST") && (m = DECIDE.matcher(path)).matches()) {
                Map<String, String> f = HttpExchangeHelper.form(ex);
                Report r = service.decide(m.group(1), f.get("staffId"), f.get("decision"));
                HttpExchangeHelper.json(ex, 200, Json.write(view(r, true)));
            } else {
                HttpExchangeHelper.json(ex, 404, error("NOT_FOUND", "No endpoint " + method + " " + path, Map.of()));
            }
        } catch (MatchingException e) {
            LOG.info(() -> e.flowId() + " " + method + " " + path + " → " + e.getMessage());
            HttpExchangeHelper.json(ex, e.httpStatus(), error(e.flowId(), e.getMessage(), e.details()));
        } catch (IllegalArgumentException e) {
            HttpExchangeHelper.json(ex, 400, error("DV-05", e.getMessage(), Map.of()));
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Unexpected error on " + method + " " + path, e);
            HttpExchangeHelper.json(ex, 500, error("INTERNAL", "Unexpected error, please try again.", Map.of()));
        }
    }

    private Map<String, Object> view(Report r, boolean forStaff) {
        Map<String, Object> o = new LinkedHashMap<>();
        o.put("id", r.id());
        o.put("targetType", r.targetType());
        o.put("targetId", r.targetId());
        o.put("targetTitle", service.titleOf(r));
        o.put("reason", r.reason());
        o.put("comment", r.comment());
        o.put("status", r.status());
        o.put("queue", r.queue());
        o.put("decision", r.decision() == null ? null : r.decision().name());
        o.put("decisionLabel", r.decision() == null ? null : r.decision().label());
        o.put("resolvedBy", r.resolvedBy());
        o.put("createdAt", r.createdAt().toString());
        if (forStaff) {                                                   // staff see the whole case
            o.put("reporterName", name(r.reporterId()));
            o.put("reportedUserName", name(r.reportedUserId()));
            o.put("content", service.textOf(r));
            o.put("trail", r.trail());
        }
        return o;
    }

    private String name(String id) {
        return users.findById(id).map(Student::name).orElse(id);
    }

    private static String required(Map<String, String> params, String name) {
        String v = params.get(name);
        if (v == null || v.isBlank()) throw new IllegalArgumentException("Missing parameter '" + name + "'");
        return v.trim();
    }

    private static String error(String code, String message, Map<String, Object> details) {
        Map<String, Object> o = new LinkedHashMap<>();
        o.put("error", code);
        o.put("message", message);
        o.putAll(details);
        return Json.write(o);
    }
}
