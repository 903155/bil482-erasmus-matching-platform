package com.sangreyoro.matching;

import com.sangreyoro.matching.business.translation.MockTranslationApiClient;
import com.sangreyoro.matching.business.translation.ProfileDescriptionService;
import com.sangreyoro.matching.business.translation.TranslationAdapter;
import com.sangreyoro.matching.presentation.MatchController;
import com.sangreyoro.matching.presentation.RegistrationController;
import com.sangreyoro.matching.presentation.WebServer;
import com.sangreyoro.matching.testkit.Test;
import com.sun.net.httpserver.HttpHandler;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.sangreyoro.matching.testkit.Assert.assertEquals;
import static com.sangreyoro.matching.testkit.Assert.assertTrue;

/** End-to-end test of UC1 through HTTP with both controllers on one server, on a random free port. */
public class RegistrationApiTest {

    @Test(id = "UC1-T10", covers = "AT-UC1-01 end to end, UC1-E1 → 401, UC1-E5 → 422 with fields, UC1-E3 → 409, UC1 + UC2 on one server")
    void registrationThroughTheHttpApi() throws Exception {
        RegistrationFixture f = new RegistrationFixture();
        var descriptions = new ProfileDescriptionService(f.uc2.users, new TranslationAdapter(new MockTranslationApiClient()));
        Map<String, HttpHandler> apis = new LinkedHashMap<>();
        apis.put("/api/", new MatchController(f.uc2.service, descriptions, f.uc2.users, f.uc2.notifications));
        apis.put("/api/register", new RegistrationController(f.service, f.uc2.users));
        WebServer server = new WebServer(0, apis);
        server.start();
        try {
            HttpClient http = HttpClient.newHttpClient();
            String base = "http://localhost:" + server.port();

            HttpResponse<String> wrong = post(http, base + "/api/register/eduroam", Map.of("username", "lucia.martin@unizar.es", "password", "x"));
            assertEquals(401, wrong.statusCode(), "UC1-E1 → 401");
            assertTrue(wrong.body().contains("\"failedAttempts\":1"), wrong.body());

            HttpResponse<String> ok = post(http, base + "/api/register/eduroam", Map.of("username", "lucia.martin@unizar.es", "password", "erasmus2026"));
            assertEquals(200, ok.statusCode(), "UC1-S4 → 200");
            Matcher m = Pattern.compile("\"token\":\"([^\"]+)\"").matcher(ok.body());
            assertTrue(m.find() && ok.body().contains("Lucía Martín"), ok.body());
            String token = m.group(1);

            Map<String, String> bad = new LinkedHashMap<>(form());
            bad.put("token", token);
            bad.put("homeUniversity", "");
            HttpResponse<String> invalid = post(http, base + "/api/register/complete", bad);
            assertEquals(422, invalid.statusCode(), "UC1-E5 → 422");
            assertTrue(invalid.body().contains("\"fields\":{\"homeUniversity\""), invalid.body());

            Map<String, String> good = new LinkedHashMap<>(form());
            good.put("token", token);
            HttpResponse<String> created = post(http, base + "/api/register/complete", good);
            assertEquals(201, created.statusCode(), "UC1-S9 → 201");
            assertTrue(created.body().contains("\"id\":\"E08\"") && created.body().contains("\"profileComplete\":true"), created.body());

            HttpResponse<String> matches = http.send(HttpRequest.newBuilder(URI.create(base
                    + "/api/matches?studentId=E08&criterion=LANGUAGE_EXCHANGE")).build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, matches.statusCode(), "UC1-S10 → the UC2 API serves the new student");

            HttpResponse<String> again = post(http, base + "/api/register/eduroam", Map.of("username", "lucia.martin@unizar.es", "password", "erasmus2026"));
            assertEquals(409, again.statusCode(), "UC1-E3 → 409");
            assertTrue(again.body().contains("\"studentId\":\"E08\""), again.body());

            HttpResponse<String> profile = http.send(HttpRequest.newBuilder(URI.create(base + "/api/register/profile/E08")).build(),
                    HttpResponse.BodyHandlers.ofString());
            assertTrue(profile.statusCode() == 200 && profile.body().contains("\"exchangePeriod\":\"Fall 2026\""), profile.body());
        } finally {
            server.stop();
        }
    }

    private static Map<String, String> form() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("type", "ERASMUS");
        m.put("department", "Computer Engineering");
        m.put("homeUniversity", "Universidad de Zaragoza");
        m.put("exchangePeriod", "Fall 2026");
        m.put("speaks", "spanish");
        m.put("learns", "turkish:A2,english:C1");
        m.put("hobbies", "photography,cooking");
        m.put("availability", "weekends");
        m.put("descriptionLanguage", "es");
        m.put("description", "Me encanta la fotografía.");
        return m;
    }

    private static HttpResponse<String> post(HttpClient http, String url, Map<String, String> data) throws Exception {
        StringBuilder body = new StringBuilder();
        data.forEach((k, v) -> body.append(body.length() == 0 ? "" : "&").append(k).append('=')
                .append(URLEncoder.encode(v, StandardCharsets.UTF_8)));
        return http.send(HttpRequest.newBuilder(URI.create(url)).header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build(), HttpResponse.BodyHandlers.ofString());
    }
}
