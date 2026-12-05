package com.sangreyoro.matching.presentation;

import com.sangreyoro.matching.business.registration.NewUser;
import com.sangreyoro.matching.business.registration.RegistrationForm;
import com.sangreyoro.matching.business.registration.RegistrationStart;
import com.sangreyoro.matching.business.registration.UserService;
import com.sangreyoro.matching.data.UserRepository;
import com.sangreyoro.matching.domain.Account;
import com.sangreyoro.matching.domain.Student;
import com.sangreyoro.matching.exception.MatchingException;
import com.sangreyoro.matching.exception.StudentNotFoundException;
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
 * Presentation Layer – JSON API of UC1 "Register &amp; Create Profile" (context /api/register).
 * Translates HTTP into calls to {@link UserService} and business exceptions into status codes; it contains
 * no registration rules.
 * <pre>
 * POST /api/register/eduroam        username, password                   → token + identity (UC1-S2…S4)
 * POST /api/register/invitation     code, name, email, password          → token + identity (UC1-A1)
 * POST /api/register/complete       token, draft, profile fields         → 201 new student  (UC1-S5…S10)
 * GET  /api/register/profile/{id}                                        → profile to edit  (FR-1.5)
 * POST /api/register/profile/{id}   draft, profile fields                → updated profile  (FR-1.5, UC1-A2)
 * </pre>
 */
public class RegistrationController implements HttpHandler {
    private static final Logger LOG = Logger.getLogger(RegistrationController.class.getName());
    private static final Pattern PROFILE = Pattern.compile("^/api/register/profile/([A-Za-z0-9-]+)$");

    private final UserService userService;
    private final UserRepository users;

    public RegistrationController(UserService userService, UserRepository users) {
        this.userService = userService;
        this.users = users;
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        String method = ex.getRequestMethod();
        try {
            Matcher m;
            if (method.equals("POST") && path.equals("/api/register/eduroam")) {
                Map<String, String> f = HttpExchangeHelper.form(ex);
                HttpExchangeHelper.json(ex, 200, Json.write(start(userService.startWithEduroam(f.get("username"), f.get("password")))));
            } else if (method.equals("POST") && path.equals("/api/register/invitation")) {
                Map<String, String> f = HttpExchangeHelper.form(ex);
                RegistrationStart s = userService.startWithInvitation(f.get("code"), f.get("name"), f.get("email"), f.get("password"));
                HttpExchangeHelper.json(ex, 200, Json.write(start(s)));
            } else if (method.equals("POST") && path.equals("/api/register/complete")) {
                Map<String, String> f = HttpExchangeHelper.form(ex);
                NewUser u = userService.complete(f.get("token"), form(f), Boolean.parseBoolean(f.get("draft")));
                Map<String, Object> o = profile(u.profile(), u.account());
                HttpExchangeHelper.json(ex, 201, Json.write(o));
            } else if (method.equals("GET") && (m = PROFILE.matcher(path)).matches()) {
                String id = m.group(1);
                Student s = users.findById(id).orElseThrow(() -> new StudentNotFoundException(id));
                HttpExchangeHelper.json(ex, 200, Json.write(profile(s, userService.account(s.id()).orElse(null))));
            } else if (method.equals("POST") && (m = PROFILE.matcher(path)).matches()) {
                Map<String, String> f = HttpExchangeHelper.form(ex);
                Student s = userService.updateProfile(m.group(1), form(f), Boolean.parseBoolean(f.get("draft")));
                HttpExchangeHelper.json(ex, 200, Json.write(profile(s, userService.account(s.id()).orElse(null))));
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

    private static RegistrationForm form(Map<String, String> f) {
        return new RegistrationForm(f.get("type"), f.get("department"), f.get("homeUniversity"), f.get("hostUniversity"),
                f.get("exchangePeriod"), f.get("speaks"), f.get("learns"), f.get("hobbies"), f.get("sports"),
                f.get("availability"), f.get("descriptionLanguage"), f.get("description"),
                !"false".equalsIgnoreCase(f.get("matchingEnabled")));   // matching is on unless switched off
    }

    private static Map<String, Object> start(RegistrationStart s) {
        Map<String, Object> o = new LinkedHashMap<>();
        o.put("token", s.token());
        o.put("name", s.fullName());
        o.put("email", s.email());
        o.put("institution", s.institution());
        o.put("method", s.method());
        o.put("expiresAt", s.expiresAt().toString());
        return o;
    }

    /** Profile with the field names of the form, so the UI can fill the editor directly (FR-1.5). */
    private static Map<String, Object> profile(Student s, Account a) {
        Map<String, Object> o = new LinkedHashMap<>();
        o.put("id", s.id());
        o.put("name", s.name());
        o.put("type", s.type());
        o.put("department", s.department());
        o.put("speaks", String.join(", ", s.nativeLanguages()));
        List<String> learns = new ArrayList<>();
        s.learningLanguages().forEach((l, lv) -> learns.add(l + ":" + lv.name()));
        o.put("learns", String.join(", ", learns));
        o.put("hobbies", String.join(", ", s.hobbies()));
        o.put("sports", String.join(", ", s.sports()));
        o.put("availability", String.join(",", s.availability()));
        o.put("descriptionLanguage", s.descriptionLanguage());
        o.put("description", s.description());
        o.put("matchingEnabled", s.matchingEnabled());
        o.put("profileComplete", s.isProfileComplete());
        if (a != null) {
            o.put("email", a.email());
            o.put("authMethod", a.authMethod());
            o.put("homeUniversity", a.homeUniversity());
            o.put("hostUniversity", a.hostUniversity());
            o.put("exchangePeriod", a.exchangePeriod());
        }
        return o;
    }

    private static String error(String code, String message, Map<String, Object> details) {
        Map<String, Object> o = new LinkedHashMap<>();
        o.put("error", code);
        o.put("message", message);
        o.putAll(details);
        return Json.write(o);
    }
}
