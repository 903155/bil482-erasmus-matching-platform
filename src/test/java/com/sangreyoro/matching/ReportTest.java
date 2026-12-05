package com.sangreyoro.matching;

import com.sangreyoro.matching.business.report.AdminHandler;
import com.sangreyoro.matching.business.report.AutomaticFilterHandler;
import com.sangreyoro.matching.business.report.ModeratorHandler;
import com.sangreyoro.matching.business.report.ReportHandler;
import com.sangreyoro.matching.domain.Event;
import com.sangreyoro.matching.domain.EventStatus;
import com.sangreyoro.matching.domain.MatchCriterion;
import com.sangreyoro.matching.domain.MatchFilter;
import com.sangreyoro.matching.domain.ModerationDecision;
import com.sangreyoro.matching.domain.Report;
import com.sangreyoro.matching.domain.ReportQueue;
import com.sangreyoro.matching.domain.ReportReason;
import com.sangreyoro.matching.domain.ReportStatus;
import com.sangreyoro.matching.exception.DuplicateReportException;
import com.sangreyoro.matching.exception.ModerationNotAllowedException;
import com.sangreyoro.matching.exception.OwnContentReportException;
import com.sangreyoro.matching.exception.ReportNotFoundException;
import com.sangreyoro.matching.exception.ReportValidationException;
import com.sangreyoro.matching.testkit.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static com.sangreyoro.matching.testkit.Assert.assertEquals;
import static com.sangreyoro.matching.testkit.Assert.assertFalse;
import static com.sangreyoro.matching.testkit.Assert.assertThrows;
import static com.sangreyoro.matching.testkit.Assert.assertTrue;

/** Tests of UC4 "Report Inappropriate Content": Chain of Responsibility, main flow, alternatives and exceptions. */
public class ReportTest {

    private static boolean candidate(ReportFixture f, String viewer, String id) {
        return f.uc3.uc2.service.findMatches(viewer, MatchCriterion.HOBBIES, MatchFilter.none()).stream()
                .anyMatch(c -> c.student().id().equals(id));
    }

    @Test(id = "UC4-T01", covers = "AT-UC4-01, UC4-S1..S4, S7, S8, Chain handler 1 (automatic filter resolves a clear case)")
    void automaticFilterResolvesClearViolation() {
        ReportFixture f = new ReportFixture();
        Event spam = f.spamEvent();
        Report r = f.service.submit("E01", "EVENT", spam.id(), "spam", "This looks like a scam");
        assertEquals(ReportStatus.RESOLVED, r.status(), "resolved without a person");
        assertEquals(ModerationDecision.HIDE_CONTENT, r.decision(), "decision recorded (UC4-S7)");
        assertEquals("Automatic filter", r.resolvedBy(), "handler recorded (UC4-S7)");
        assertTrue(r.resolvedAt() != null, "date recorded (UC4-S7)");
        assertEquals(EventStatus.HIDDEN, spam.status(), "content hidden");
        assertFalse(f.uc3.service.search(null, null).contains(spam), "hidden event no longer listed");
        assertTrue(f.uc3.messages("E01").get(0).startsWith("Your report about the event \"Crypto meetup\" was reviewed: content hidden"),
                "reporter notified: " + f.uc3.messages("E01"));
        String toOwner = f.uc3.messages("L05").get(0);
        assertTrue(toOwner.startsWith("Moderation of your event"), "reported user notified: " + toOwner);
        assertFalse(toOwner.contains("María") || toOwner.contains("E01"), "the reporter is never named to the reported user");
    }

    @Test(id = "UC4-T02", covers = "UC4-S4 → S5, Chain (no clear violation → passed on → moderators' queue)")
    void unclearCaseGoesToTheModeratorQueue() {
        ReportFixture f = new ReportFixture();
        Report r = f.service.submit("L01", "PROFILE", "E04", "FAKE_PROFILE", "Photos look copied");
        assertEquals(ReportStatus.OPEN, r.status(), "status Open");
        assertEquals(ReportQueue.MODERATOR, r.queue(), "moderators' queue");
        assertEquals("Moderator level", r.heldBy(), "held by the moderator handler");
        assertEquals(3, r.trail().size(), "submitted + filter + moderator: " + r.trail());
        assertTrue(r.trail().get(1).contains("passed to the next handler"), r.trail().get(1));
        assertEquals(List.of(r), f.service.queueOf("MOD-1"), "visible to moderators");
        assertTrue(f.service.queueOf("ADM-1").isEmpty(), "not visible to administrators yet");
        assertTrue(f.uc3.messages("E04").isEmpty(), "the reported user is not told about an open report");
    }

    @Test(id = "UC4-T03", covers = "UC4-A2 (moderator dismisses, content stays visible), UC4-S8")
    void moderatorDismisses() {
        ReportFixture f = new ReportFixture();
        Report r = f.service.submit("L01", "PROFILE", "E04", "OTHER", "");
        f.service.decide(r.id(), "MOD-1", "DISMISS");
        assertEquals(ReportStatus.DISMISSED, r.status(), "closed as Dismissed");
        assertEquals("Moderator Deniz", r.resolvedBy(), "who decided");
        assertTrue(candidate(f, "L02", "E04"), "the profile is still shown in matching");
        assertTrue(f.uc3.messages("L01").get(0).contains("no violation was found"), "reporter told the outcome");
        assertTrue(f.uc3.messages("E04").isEmpty(), "nothing to the reported user");
        assertTrue(f.service.queueOf("MOD-1").isEmpty(), "queue empty");
    }

    @Test(id = "UC4-T04", covers = "UC4-S5 (moderator warns the user or hides the content), FR-2.5")
    void moderatorWarnsOrHides() {
        ReportFixture f = new ReportFixture();
        Report warn = f.service.submit("L01", "PROFILE", "E04", "OFFENSIVE_LANGUAGE", "Rude messages");
        f.service.decide(warn.id(), "MOD-1", "WARN_USER");
        assertEquals(ReportStatus.RESOLVED, warn.status(), "resolved");
        assertTrue(f.uc3.messages("E04").get(0).startsWith("Warning: your profile was reported for offensive language"), f.uc3.messages("E04").toString());

        assertTrue(candidate(f, "L03", "E05"), "E05 is a candidate before");
        Report hide = f.service.submit("L02", "PROFILE", "E05", "FAKE_PROFILE", "Not a real student");
        f.service.decide(hide.id(), "MOD-1", "HIDE_CONTENT");
        assertFalse(candidate(f, "L03", "E05"), "a hidden profile is never shown in matching");
    }

    @Test(id = "UC4-T05", covers = "UC4-S6 (moderator escalates, administrator suspends), Chain continues after the moderator")
    void escalationReachesTheAdministrator() {
        ReportFixture f = new ReportFixture();
        Report r = f.service.submit("E02", "PROFILE", "L07", "HARASSMENT", "Keeps sending messages after I said no");
        f.service.decide(r.id(), "MOD-1", "ESCALATE");
        assertEquals(ReportQueue.ADMIN, r.queue(), "administrators' queue");
        assertEquals(ReportStatus.PENDING, r.status(), "pending for an administrator");
        assertEquals("Administrator level", r.heldBy(), "held by the admin handler");
        assertThrows(ModerationNotAllowedException.class, () -> f.service.decide(r.id(), "MOD-1", "WARN_USER"), "no longer in the moderators' queue");
        f.service.decide(r.id(), "ADM-1", "SUSPEND_ACCOUNT");
        assertEquals(ReportStatus.RESOLVED, r.status(), "resolved");
        assertFalse(f.uc3.uc2.users.findById("L07").orElseThrow().matchingEnabled(), "suspended account is hidden");
        assertTrue(f.uc3.messages("L07").get(0).contains("account suspended"), f.uc3.messages("L07").toString());
    }

    @Test(id = "UC4-T06", covers = "UC4-S6 (serious and repeated case skips the moderator)")
    void repeatedHarassmentGoesStraightToTheAdministrator() {
        ReportFixture f = new ReportFixture();
        f.service.decide(f.service.submit("E01", "PROFILE", "L07", "OFFENSIVE_LANGUAGE", "").id(), "MOD-1", "WARN_USER");
        f.service.decide(f.service.submit("E03", "PROFILE", "L07", "OFFENSIVE_LANGUAGE", "").id(), "MOD-1", "WARN_USER");
        Report third = f.service.submit("E05", "PROFILE", "L07", "HARASSMENT", "Again");
        assertEquals(ReportQueue.ADMIN, third.queue(), "administrators' queue directly");
        assertTrue(third.trail().stream().anyMatch(l -> l.contains("serious and repeated case (2 earlier actions")), third.trail().toString());
        Report other = f.service.submit("E06", "PROFILE", "L07", "SPAM", "");
        assertEquals(ReportQueue.MODERATOR, other.queue(), "a non-serious reason still goes to the moderators");
    }

    @Test(id = "UC4-T07", covers = "UC4-E1, UC4-E2, UC4-E3, UC4-A1, DV-11")
    void invalidReportsAreRejected() {
        ReportFixture f = new ReportFixture();
        ReportValidationException e3 = assertThrows(ReportValidationException.class,
                () -> f.service.submit("L01", "PROFILE", "E04", "", "x"), "UC4-E3 missing reason");
        assertTrue(e3.fieldErrors().containsKey("reason"), e3.fieldErrors().toString());
        assertThrows(ReportValidationException.class, () -> f.service.submit("L01", "PROFILE", "E04", "SPAM", "x".repeat(501)), "comment too long");
        assertThrows(OwnContentReportException.class, () -> f.service.submit("L01", "PROFILE", "L01", "SPAM", ""), "UC4-E2 own profile");
        Event mine = f.uc3.service.create("L01", EventFixture.form("My event", "social", 5));
        assertThrows(OwnContentReportException.class, () -> f.service.submit("L01", "EVENT", mine.id(), "SPAM", ""), "UC4-E2 own event");
        assertThrows(ReportNotFoundException.class, () -> f.service.submit("L01", "PROFILE", "X99", "SPAM", ""), "DV-11 unknown content");
        Report first = f.service.submit("L01", "PROFILE", "E04", "SPAM", "");
        assertThrows(DuplicateReportException.class, () -> f.service.submit("L01", "PROFILE", "E04", "OTHER", ""), "UC4-E1 still open");
        f.service.decide(first.id(), "MOD-1", "DISMISS");
        f.service.submit("L01", "PROFILE", "E04", "OTHER", "New problem");          // allowed once the first is closed
        assertEquals(2, f.reports.findAll().size(), "only valid reports stored (UC4-A1: nothing stored on errors)");
    }

    @Test(id = "UC4-T08", covers = "UC4-E4, Chain metrics (new handler with 0 lines changed in ReportService, end of chain keeps the report)")
    void chainCanBeChangedWithoutTouchingTheService() throws Exception {
        // A new level between filter and moderators: incomplete "other" reports are dismissed automatically.
        ReportFixture probe = new ReportFixture();
        ReportHandler incomplete = new ReportHandler() {
            @Override public String name() { return "Incomplete report filter"; }
            @Override public void handle(Report r) {
                if (r.reason() == ReportReason.OTHER && r.comment().isBlank()) {
                    r.close(ModerationDecision.DISMISS, name(), probe.uc3.clock.instant());
                    r.log(name() + ": 'other' without a comment → dismissed.");
                } else passToNext(r);
            }
        };
        ReportHandler first = new AutomaticFilterHandler(probe.actions, probe.uc3.clock);
        first.linkWith(incomplete).linkWith(new ModeratorHandler(probe.reports)).linkWith(new AdminHandler());
        ReportFixture f = new ReportFixture(first);
        assertEquals(ReportStatus.DISMISSED, f.service.submit("L01", "PROFILE", "E04", "OTHER", "").status(), "new handler used");
        assertEquals(ReportQueue.MODERATOR, f.service.submit("L02", "PROFILE", "E04", "SPAM", "").queue(), "the rest of the chain still works");

        // UC4-E4: a chain where nobody takes the report keeps it as PENDING for the administrators.
        ReportFixture shortChain = new ReportFixture(new AutomaticFilterHandler(probe.actions, probe.uc3.clock));
        Report r = shortChain.service.submit("L01", "PROFILE", "E04", "SPAM", "");
        assertEquals(ReportStatus.PENDING, r.status(), "never discarded");
        assertEquals(List.of(r), shortChain.service.queueOf("ADM-1"), "waiting for an administrator");

        String source = Files.readString(Path.of("src/main/java/com/sangreyoro/matching/business/report/ReportService.java"));
        assertFalse(source.contains("new AutomaticFilterHandler") || source.contains("new ModeratorHandler"),
                "ReportService does not build or know the concrete handlers");
    }

    @Test(id = "UC4-T09", covers = "DV-12 (only the right staff member can decide, once)")
    void onlyTheRightStaffCanDecide() {
        ReportFixture f = new ReportFixture();
        Report r = f.service.submit("L01", "PROFILE", "E04", "SPAM", "");
        assertThrows(ModerationNotAllowedException.class, () -> f.service.decide(r.id(), "E01", "DISMISS"), "a student cannot decide");
        assertThrows(ModerationNotAllowedException.class, () -> f.service.decide(r.id(), "ADM-1", "DISMISS"), "not in the admin queue");
        assertThrows(ModerationNotAllowedException.class, () -> f.service.decide(r.id(), "MOD-1", "BAN_ACCOUNT"), "ban is for administrators");
        f.service.decide(r.id(), "MOD-1", "DISMISS");
        assertThrows(ModerationNotAllowedException.class, () -> f.service.decide(r.id(), "MOD-1", "DISMISS"), "already closed");
        assertThrows(ModerationNotAllowedException.class, () -> f.service.queueOf("E01"), "students have no queue");
    }
}
