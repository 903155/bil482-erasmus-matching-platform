package com.sangreyoro.matching.presentation;

import com.sangreyoro.matching.business.event.EventForm;
import com.sangreyoro.matching.business.event.EventService;
import com.sangreyoro.matching.data.UserRepository;
import com.sangreyoro.matching.domain.Event;
import com.sangreyoro.matching.domain.EventCategory;
import com.sangreyoro.matching.domain.Student;
import com.sangreyoro.matching.exception.MatchingException;
import com.sangreyoro.matching.util.Json;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Presentation Layer – JSON API of UC3 "Create/Join Event &amp; Get Notified" (context /api/events).
 * <pre>
 * GET  /api/events?studentId&amp;category&amp;language          → events with the flags of this student (UC3-S5)
 * POST /api/events                    organiserId + fields  → 201 new event                    (UC3-S1…S4)
 * POST /api/events/{id}/join|leave|follow|unfollow  studentId                                  (UC3-S6…S8, A1, E2)
 * POST /api/events/{id}/update        studentId + fields                                       (UC3-S9)
 * POST /api/events/{id}/cancel        studentId                                                (UC3-S9)
 * GET  /api/events/categories?studentId                     → followed categories              (UC3-A2)
 * POST /api/events/categories/{c}/follow|unfollow  studentId                                   (UC3-A2)
 * </pre>
 */
public class EventController implements HttpHandler {
    private static final Logger LOG = Logger.getLogger(EventController.class.getName());
    private static final Pattern ACTION = Pattern.compile("^/api/events/(EV-[0-9]+)/(join|leave|follow|unfollow|update|cancel)$");
    private static final Pattern CATEGORY = Pattern.compile("^/api/events/categories/([A-Za-z]+)/(follow|unfollow)$");

    private final EventService service;
    private final UserRepository users;
    private final Clock clock;

    public EventController(EventService service, UserRepository users, Clock clock) {
        this.service = service;
        this.users = users;
        this.clock = clock;
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        String method = ex.getRequestMethod();
        try {
            Matcher m;
            if (method.equals("GET") && (path.equals("/api/events") || path.equals("/api/events/"))) {
                Map<String, String> q = HttpExchangeHelper.query(ex);
                String me = required(q, "studentId");
                String cat = q.get("category");
                EventCategory category = cat == null || cat.isBlank() ? null : EventCategory.parse(cat);
                List<Object> out = new ArrayList<>();
                for (Event e : service.search(category, q.get("language"))) out.add(view(e, me));
                HttpExchangeHelper.json(ex, 200, Json.write(out));
            } else if (method.equals("POST") && (path.equals("/api/events") || path.equals("/api/events/"))) {
                Map<String, String> f = HttpExchangeHelper.form(ex);
                Event e = service.create(required(f, "organiserId"), form(f));
                HttpExchangeHelper.json(ex, 201, Json.write(view(e, e.organiserId())));
            } else if (method.equals("GET") && path.equals("/api/events/categories")) {
                List<Object> out = new ArrayList<>();
                service.followedCategories(required(HttpExchangeHelper.query(ex), "studentId")).forEach(c -> out.add(c.name()));
                HttpExchangeHelper.json(ex, 200, Json.write(out));
            } else if (method.equals("POST") && (m = CATEGORY.matcher(path)).matches()) {
                String me = required(HttpExchangeHelper.form(ex), "studentId");
                EventCategory c = EventCategory.parse(m.group(1));
                if (c == null) throw new IllegalArgumentException("Unknown category " + m.group(1));
                if (m.group(2).equals("follow")) service.followCategory(me, c); else service.unfollowCategory(me, c);
                HttpExchangeHelper.json(ex, 200, Json.write(Map.of("category", c.name(), "following", m.group(2).equals("follow"))));
            } else if (method.equals("POST") && (m = ACTION.matcher(path)).matches()) {
                Map<String, String> f = HttpExchangeHelper.form(ex);
                String me = required(f, "studentId");
                String id = m.group(1);
                Event e = switch (m.group(2)) {
                    case "join" -> service.join(id, me);
                    case "leave" -> service.leave(id, me);
                    case "follow" -> service.follow(id, me);
                    case "unfollow" -> { service.unfollow(id, me); yield service.requireEvent(id); }
                    case "update" -> service.update(id, me, form(f));
                    default -> service.cancel(id, me);
                };
                HttpExchangeHelper.json(ex, 200, Json.write(view(e, me)));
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

    private static EventForm form(Map<String, String> f) {
        return new EventForm(f.get("title"), f.get("description"), f.get("category"), f.get("startsAt"), f.get("place"),
                f.get("capacity"), f.get("languages"));
    }

    private Map<String, Object> view(Event e, String viewerId) {
        Map<String, Object> o = new LinkedHashMap<>();
        o.put("id", e.id());
        o.put("title", e.title());
        o.put("description", e.description());
        o.put("category", e.category());
        o.put("startsAt", LocalDateTime.ofInstant(e.startsAt(), clock.getZone()).toString());   // for datetime-local inputs
        o.put("place", e.place());
        o.put("capacity", e.capacity());
        o.put("participantCount", e.participants().size());
        o.put("full", e.isFull());
        o.put("languages", e.languages());
        o.put("status", e.status());
        o.put("organiserId", e.organiserId());
        o.put("organiserName", users.findById(e.organiserId()).map(Student::name).orElse(e.organiserId()));
        o.put("isOrganiser", e.organiserId().equals(viewerId));
        o.put("joined", e.isParticipant(viewerId));
        o.put("following", service.isFollowing(e.id(), viewerId));
        return o;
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
