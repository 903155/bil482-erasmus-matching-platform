package com.sangreyoro.matching;

import com.sangreyoro.matching.business.MatchingService;
import com.sangreyoro.matching.business.authentication.EduroamAdapter;
import com.sangreyoro.matching.business.event.EventService;
import com.sangreyoro.matching.business.report.ModerationChain;
import com.sangreyoro.matching.business.report.PlatformModerationActions;
import com.sangreyoro.matching.business.report.ReportService;
import com.sangreyoro.matching.business.authentication.MockEduroamRadiusClient;
import com.sangreyoro.matching.business.registration.StudentCreators;
import com.sangreyoro.matching.business.registration.UserService;
import com.sangreyoro.matching.business.notification.InAppNotificationObserver;
import com.sangreyoro.matching.business.notification.MatchAuditLogObserver;
import com.sangreyoro.matching.business.notification.MatchEventPublisher;
import com.sangreyoro.matching.business.strategy.MatchingStrategyRegistry;
import com.sangreyoro.matching.business.translation.MockTranslationApiClient;
import com.sangreyoro.matching.business.translation.ProfileDescriptionService;
import com.sangreyoro.matching.business.translation.TranslationAdapter;
import com.sangreyoro.matching.data.CsvUserRepository;
import com.sangreyoro.matching.data.InMemoryAccountRepository;
import com.sangreyoro.matching.data.InMemoryEventRepository;
import com.sangreyoro.matching.data.InMemoryReportRepository;
import com.sangreyoro.matching.data.InMemoryInvitationCodeRepository;
import com.sangreyoro.matching.data.InMemoryMatchRepository;
import com.sangreyoro.matching.data.InMemoryNotificationRepository;
import com.sangreyoro.matching.data.UserRepository;
import com.sangreyoro.matching.presentation.EventController;
import com.sangreyoro.matching.presentation.MatchController;
import com.sangreyoro.matching.presentation.RegistrationController;
import com.sangreyoro.matching.presentation.ReportController;
import com.sangreyoro.matching.presentation.WebServer;
import com.sangreyoro.matching.util.LoggingConfig;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.Level;

/**
 * Composition root: creates every component of the three layers and connects them (manual Dependency
 * Injection). This is the only class that knows the concrete implementations.
 * <p>
 * Usage: {@code java -jar matching-uc2.jar [port] [students.csv]} (defaults: 8080, data/students.csv,
 * or the copy packaged in the jar).
 */
public final class MatchingApplication {
    private MatchingApplication() {
    }

    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        Path data = Path.of(args.length > 1 ? args[1] : System.getenv().getOrDefault("STUDENTS_FILE", "data/students.csv"));
        LoggingConfig.init(Level.parse(System.getenv().getOrDefault("LOG_LEVEL", "INFO")), true);

        // Data Access Layer
        UserRepository users = Files.exists(data) ? CsvUserRepository.fromFile(data)
                : CsvUserRepository.fromClasspath("/data/students.csv");
        var matches = new InMemoryMatchRepository();
        var notifications = new InMemoryNotificationRepository();

        // Business Layer – Observer: attach the observers to the subject
        Clock clock = Clock.systemDefaultZone();
        MatchEventPublisher events = new MatchEventPublisher();
        events.attach(new InAppNotificationObserver(notifications, clock));
        events.attach(new MatchAuditLogObserver());

        // Business Layer – Strategy: register the three matching criteria
        MatchingService matching = new MatchingService(users, matches, MatchingStrategyRegistry.withDefaults(), events, clock);

        // Business Layer – Adapter: the mock third-party API behind our TranslationService interface
        ProfileDescriptionService descriptions = new ProfileDescriptionService(users,
                new TranslationAdapter(new MockTranslationApiClient()));

        // UC1 – Business Layer: Adapter (mock eduroam behind AuthenticationProvider) + Factory Method (creators)
        UserService userService = new UserService(users, new InMemoryAccountRepository(),
                InMemoryInvitationCodeRepository.withDemoCodes(), new EduroamAdapter(new MockEduroamRadiusClient()),
                StudentCreators.withDefaults(), clock);

        // UC3 – Business Layer: Observer (EventService keeps one subject per event and per category)
        var eventRepository = InMemoryEventRepository.withDemoEvents(clock);
        EventService eventService = new EventService(eventRepository, users, matches, notifications, clock);

        // UC4 – Business Layer: Chain of Responsibility (automatic filter → moderator → administrator)
        var reports = new InMemoryReportRepository();
        var moderation = new PlatformModerationActions(users, eventRepository);
        ReportService reportService = new ReportService(reports, moderation, ModerationChain.standard(moderation, reports, clock),
                ReportService.DEMO_STAFF, notifications, clock);

        // Presentation Layer: one API controller per use case
        Map<String, com.sun.net.httpserver.HttpHandler> apis = new LinkedHashMap<>();
        apis.put("/api/", new MatchController(matching, descriptions, users, notifications));   // UC2
        apis.put("/api/register", new RegistrationController(userService, users));            // UC1
        apis.put("/api/events", new EventController(eventService, users, clock));               // UC3
        apis.put("/api/reports", new ReportController(reportService, users));                   // UC4
        WebServer server = new WebServer(port, apis);
        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
        server.start();
    }
}
