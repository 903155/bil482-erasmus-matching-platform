package com.sangreyoro.matching;

import com.sangreyoro.matching.business.translation.MockTranslationApiClient;
import com.sangreyoro.matching.business.translation.ProfileDescriptionService;
import com.sangreyoro.matching.business.translation.TranslationAdapter;
import com.sangreyoro.matching.presentation.EventController;
import com.sangreyoro.matching.presentation.MatchController;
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

/** End-to-end test of UC3 through HTTP, including the notification panel of the UC2 API (UC3-S10). */
public class EventApiTest {

    @Test(id = "UC3-T10", covers = "AT-UC3-01/02 end to end, UC3-E1 → 422, UC3-E2 → 409, UC3-S10 read/unread through the API")
    void eventsThroughTheHttpApi() throws Exception {
        EventFixture f = new EventFixture();
        var descriptions = new ProfileDescriptionService(f.uc2.users, new TranslationAdapter(new MockTranslationApiClient()));
        Map<String, HttpHandler> apis = new LinkedHashMap<>();
        apis.put("/api/", new MatchController(f.uc2.service, descriptions, f.uc2.users, f.uc2.notifications));
        apis.put("/api/events", new EventController(f.service, f.uc2.users, f.clock));
        WebServer server = new WebServer(0, apis);
        server.start();
        try {
            HttpClient http = HttpClient.newHttpClient();
            String base = "http://localhost:" + server.port();

            HttpResponse<String> invalid = post(http, base + "/api/events", Map.of("organiserId", "L01", "title", "", "capacity", "0"));
            assertEquals(422, invalid.statusCode(), "UC3-E1 → 422");
            assertTrue(invalid.body().contains("\"fields\":{\"title\""), invalid.body());

            HttpResponse<String> created = post(http, base + "/api/events", Map.of("organiserId", "L01", "title", "Çay & conversation",
                    "category", "LANGUAGE", "startsAt", "2026-12-20T18:00", "place", "Café", "capacity", "1", "languages", "turkish,spanish"));
            assertEquals(201, created.statusCode(), "UC3-S3 → 201");
            Matcher m = Pattern.compile("\"id\":\"(EV-[0-9]+)\"").matcher(created.body());
            assertTrue(m.find() && created.body().contains("\"isOrganiser\":true"), created.body());
            String id = m.group(1);

            assertEquals(200, post(http, base + "/api/events/" + id + "/join", Map.of("studentId", "E01")).statusCode(), "join → 200");
            HttpResponse<String> full = post(http, base + "/api/events/" + id + "/join", Map.of("studentId", "E02"));
            assertEquals(409, full.statusCode(), "UC3-E2 → 409");
            assertTrue(full.body().contains("UC3-E2"), full.body());

            HttpResponse<String> list = get(http, base + "/api/events?studentId=E01&category=LANGUAGE");
            assertTrue(list.body().contains("\"joined\":true") && list.body().contains("\"full\":true"), list.body());

            HttpResponse<String> notes = get(http, base + "/api/notifications?studentId=L01");
            assertTrue(notes.body().contains("joined your event") && notes.body().contains("\"read\":false"), notes.body());
            HttpResponse<String> read = post(http, base + "/api/notifications/read", Map.of("studentId", "L01"));
            assertTrue(read.statusCode() == 200 && !read.body().contains("\"read\":false"), read.body());
        } finally {
            server.stop();
        }
    }

    private static HttpResponse<String> get(HttpClient http, String url) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create(url)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private static HttpResponse<String> post(HttpClient http, String url, Map<String, String> data) throws Exception {
        StringBuilder body = new StringBuilder();
        data.forEach((k, v) -> body.append(body.length() == 0 ? "" : "&").append(k).append('=')
                .append(URLEncoder.encode(v, StandardCharsets.UTF_8)));
        return http.send(HttpRequest.newBuilder(URI.create(url)).header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build(), HttpResponse.BodyHandlers.ofString());
    }
}
