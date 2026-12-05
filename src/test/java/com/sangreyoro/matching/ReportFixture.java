package com.sangreyoro.matching;

import com.sangreyoro.matching.business.event.EventForm;
import com.sangreyoro.matching.business.report.ModerationChain;
import com.sangreyoro.matching.business.report.PlatformModerationActions;
import com.sangreyoro.matching.business.report.ReportHandler;
import com.sangreyoro.matching.business.report.ReportService;
import com.sangreyoro.matching.data.InMemoryReportRepository;
import com.sangreyoro.matching.domain.Event;

/**
 * Builds the UC4 object graph for tests on top of the UC3 {@link EventFixture} (same students, events and
 * notification panel), with the standard chain or with a chain given by the test.
 */
final class ReportFixture {
    final EventFixture uc3 = new EventFixture();
    final InMemoryReportRepository reports = new InMemoryReportRepository();
    final PlatformModerationActions actions = new PlatformModerationActions(uc3.uc2.users, uc3.events);
    final ReportService service;

    ReportFixture() {
        this(null);
    }

    ReportFixture(ReportHandler chain) {
        service = new ReportService(reports, actions, chain != null ? chain : ModerationChain.standard(actions, reports, uc3.clock),
                ReportService.DEMO_STAFF, uc3.uc2.notifications, uc3.clock);
    }

    /** An event of L05 whose description breaks the rules (banned words and a link). */
    Event spamEvent() {
        return uc3.service.create("L05", new EventForm("Crypto meetup", "Free money for everyone! www.example.com", "social",
                "2026-12-20T18:00", "Online", "50", "english"));
    }
}
