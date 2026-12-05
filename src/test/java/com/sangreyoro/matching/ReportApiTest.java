package com.sangreyoro.matching;

import com.sangreyoro.matching.presentation.ReportController;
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

/** End-to-end test of UC4 through HTTP: report, moderator queue, escalation and administrator decision. */
public class ReportApiTest {

    @Test(id = "UC4-T10", covers = "AT-UC4-01/02 end to end, UC4-E3 → 422, UC4-E2 → 403, UC4-E1 → 409, privacy of the reporter in the API")
    void reportsThroughTheHttpApi() throws Exception {
        ReportFixture f = new ReportFixture();
        Map<String, HttpHandler> apis = new LinkedHashMap<>();
        apis.put("/api/reports", new ReportController(f.service, f.uc3.uc2.users));
        WebServer server = new WebServer(0, apis);
        server.start();
        try {
            HttpClient http = HttpClient.newHttpClient();
            String base = "http://localhost:" + server.port();
            assertEquals(422, post(http, base + "/api/reports", Map.of("reporterId", "L01", "targetType", "PROFILE", "targetId", "E04")).statusCode(), "UC4-E3 → 422");
            assertEquals(403, post(http, base + "/api/reports", Map.of("reporterId", "L01", "targetType", "PROFILE", "targetId", "L01", "reason", "SPAM")).statusCode(), "UC4-E2 → 403");

            HttpResponse<String> created = post(http, base + "/api/reports", Map.of("reporterId", "L01", "targetType", "PROFILE",
                    "targetId", "E04", "reason", "HARASSMENT", "comment", "Insults in chat"));
            assertEquals(201, created.statusCode(), "UC4-S3 → 201");
            assertTrue(created.body().contains("\"queue\":\"MODERATOR\"") && !created.body().contains("trail"), created.body());
            Matcher m = Pattern.compile("\"id\":\"(R-[0-9]+)\"").matcher(created.body());
            assertTrue(m.find(), created.body());
            String id = m.group(1);
            assertEquals(409, post(http, base + "/api/reports", Map.of("reporterId", "L01", "targetType", "PROFILE", "targetId", "E04", "reason", "SPAM")).statusCode(), "UC4-E1 → 409");

            HttpResponse<String> queue = http.send(HttpRequest.newBuilder(URI.create(base + "/api/reports/queue?staffId=MOD-1")).build(), HttpResponse.BodyHandlers.ofString());
            assertTrue(queue.body().contains("\"reporterName\":\"Emre Yılmaz\"") && queue.body().contains("\"trail\""), "staff see the whole case: " + queue.body());

            assertEquals(200, post(http, base + "/api/reports/" + id + "/decide", Map.of("staffId", "MOD-1", "decision", "ESCALATE")).statusCode(), "escalate");
            HttpResponse<String> banned = post(http, base + "/api/reports/" + id + "/decide", Map.of("staffId", "ADM-1", "decision", "BAN_ACCOUNT"));
            assertTrue(banned.statusCode() == 200 && banned.body().contains("\"status\":\"RESOLVED\""), banned.body());

            HttpResponse<String> mine = http.send(HttpRequest.newBuilder(URI.create(base + "/api/reports/mine?studentId=L01")).build(), HttpResponse.BodyHandlers.ofString());
            assertTrue(mine.body().contains("\"decisionLabel\":\"Account banned\""), mine.body());
            assertTrue(f.uc3.messages("E04").stream().noneMatch(s -> s.contains("Emre")), "the reported user never sees the reporter");
        } finally {
            server.stop();
        }
    }

    private static HttpResponse<String> post(HttpClient http, String url, Map<String, String> data) throws Exception {
        StringBuilder body = new StringBuilder();
        data.forEach((k, v) -> body.append(body.length() == 0 ? "" : "&").append(k).append('=')
                .append(URLEncoder.encode(v, StandardCharsets.UTF_8)));
        return http.send(HttpRequest.newBuilder(URI.create(url)).header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build(), HttpResponse.BodyHandlers.ofString());
    }
}
