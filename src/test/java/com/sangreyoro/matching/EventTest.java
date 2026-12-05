package com.sangreyoro.matching;

import com.sangreyoro.matching.business.event.EventChange;
import com.sangreyoro.matching.business.event.EventChangeType;
import com.sangreyoro.matching.business.event.EventForm;
import com.sangreyoro.matching.business.event.EventObserver;
import com.sangreyoro.matching.business.event.StudentEventObserver;
import com.sangreyoro.matching.domain.Event;
import com.sangreyoro.matching.domain.EventCategory;
import com.sangreyoro.matching.domain.EventStatus;
import com.sangreyoro.matching.domain.MatchCriterion;
import com.sangreyoro.matching.exception.AlreadyJoinedException;
import com.sangreyoro.matching.exception.EventFullException;
import com.sangreyoro.matching.exception.EventNotJoinableException;
import com.sangreyoro.matching.exception.EventValidationException;
import com.sangreyoro.matching.exception.InvalidEventActionException;
import com.sangreyoro.matching.testkit.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static com.sangreyoro.matching.testkit.Assert.assertEquals;
import static com.sangreyoro.matching.testkit.Assert.assertFalse;
import static com.sangreyoro.matching.testkit.Assert.assertThrows;
import static com.sangreyoro.matching.testkit.Assert.assertTrue;

/** Tests of UC3 "Create/Join Event & Get Notified": Observer pattern, main flow, alternatives and exceptions. */
public class EventTest {

    @Test(id = "UC3-T01", covers = "AT-UC3-01, UC3-S1..S4, FR-3.1, FR-3.3, Observer (organiser attached, followers and matches notified)")
    void createdEventIsStoredAndInterestedStudentsAreNotified() {
        EventFixture f = new EventFixture();
        f.service.followCategory("E01", EventCategory.LANGUAGE);                     // follower of the category
        var r = f.uc2.service.sendRequest("L01", "E03", MatchCriterion.HOBBIES);       // E03 = confirmed match of L01
        f.uc2.service.respond(r.id(), "E03", true);
        int before = f.messages("E03").size();

        Event e = f.service.create("L01", EventFixture.form("Language café", "language", 10));
        assertEquals(e, f.events.findById(e.id()).orElseThrow(), "event stored (UC3-S3)");
        assertTrue(f.service.subject(e.id()).isAttached(new StudentEventObserver("L01", f.uc2.notifications, f.clock)),
                "organiser attached as observer (UC3-S3)");
        assertTrue(f.messages("E01").get(0).startsWith("New language event by Emre Yılmaz"), "category follower notified: " + f.messages("E01"));
        assertEquals(before + 1, f.messages("E03").size(), "confirmed match notified (UC3-S4)");
        assertTrue(f.messages("L01").stream().noneMatch(m -> m.contains("New language event")), "the organiser is not notified about own action");
        assertTrue(f.messages("E02").isEmpty(), "students who are not interested receive nothing");
    }

    @Test(id = "UC3-T02", covers = "UC3-S2, UC3-E1 (every invalid field reported, nothing stored)")
    void invalidEventIsRejectedWithAllFields() {
        EventFixture f = new EventFixture();
        EventForm bad = new EventForm("", "x".repeat(1001), "party", "2026-12-01T10:00", "", "0", "");
        EventValidationException e = assertThrows(EventValidationException.class, () -> f.service.create("L01", bad), "UC3-E1");
        assertEquals(List.of("title", "category", "startsAt", "place", "capacity", "languages", "description"),
                List.copyOf(e.fieldErrors().keySet()), "all invalid fields at once");
        assertEquals(0, f.events.findAll().size(), "nothing stored");
        EventForm noDate = new EventForm("Walk", "", "social", "tomorrow", "Park", "abc", "english");
        EventValidationException e2 = assertThrows(EventValidationException.class, () -> f.service.create("L01", noDate), "unparsable");
        assertTrue(e2.fieldErrors().containsKey("startsAt") && e2.fieldErrors().containsKey("capacity"), e2.fieldErrors().toString());
    }

    @Test(id = "UC3-T03", covers = "AT-UC3-02, UC3-S6..S8, UC3-E3, FR-3.2, DV-10")
    void joiningAddsParticipantAndNotifiesTheOrganiser() {
        EventFixture f = new EventFixture();
        Event e = f.service.create("L01", EventFixture.form("Tea and Turkish", "language", 5));
        f.service.join(e.id(), "E01");
        assertTrue(e.isParticipant("E01"), "participant added (UC3-S7)");
        assertTrue(f.service.isFollowing(e.id(), "E01"), "participant attached as observer (UC3-S7)");
        assertEquals("María García joined your event \"Tea and Turkish\" (1/5).", f.messages("L01").get(0), "organiser notified (UC3-S8)");
        assertTrue(f.messages("E01").isEmpty(), "the participant is not notified about own join");
        assertThrows(AlreadyJoinedException.class, () -> f.service.join(e.id(), "E01"), "UC3-E3");
        assertThrows(InvalidEventActionException.class, () -> f.service.join(e.id(), "L01"), "organiser cannot join own event");
        f.service.join(e.id(), "E02");
        assertTrue(f.messages("E01").isEmpty(), "other participants are not told about joins");
    }

    @Test(id = "UC3-T04", covers = "UC3-E2 (full event, follow, place available), UC3-A1")
    void fullEventCanBeFollowedAndFreedPlaceIsAnnounced() {
        EventFixture f = new EventFixture();
        Event e = f.service.create("L05", EventFixture.form("Football", "sports", 2));
        f.service.join(e.id(), "E01");
        f.service.join(e.id(), "E06");
        assertTrue(e.isFull(), "capacity reached");
        assertThrows(EventFullException.class, () -> f.service.join(e.id(), "E02"), "UC3-E2");
        f.service.follow(e.id(), "E02");                       // waits for a place
        f.service.leave(e.id(), "E06");                        // UC3-A1
        assertFalse(e.isParticipant("E06"), "participant removed");
        assertFalse(f.service.isFollowing(e.id(), "E06"), "participant detached");
        assertTrue(f.messages("L05").get(0).contains("left your event"), "organiser told about the leave: " + f.messages("L05"));
        assertTrue(f.messages("E02").get(0).startsWith("A place is free again"), "follower told about the free place");
        assertTrue(f.messages("E01").isEmpty(), "a participant is not told about a free place");
        f.service.join(e.id(), "E02");
        assertTrue(e.isParticipant("E02"), "the follower joined the freed place");
    }

    @Test(id = "UC3-T05", covers = "UC3-S9, UC3-E4, FR-3.1, FR-3.3, DV-10 (update and cancel reach every observer)")
    void updateAndCancelNotifyEveryObserver() {
        EventFixture f = new EventFixture();
        Event e = f.service.create("E02", EventFixture.form("Board games", "social", 6));
        f.service.join(e.id(), "L03");
        f.service.follow(e.id(), "L06");
        assertThrows(InvalidEventActionException.class, () -> f.service.cancel(e.id(), "L03"), "only the organiser can cancel");
        f.service.update(e.id(), "E02", new EventForm("Board games", "", "social", "2026-12-21T19:30", "Room 104", "6", "english"));
        assertTrue(f.messages("L03").get(0).startsWith("\"Board games\" was updated: 21 Dec, 19:30, Room 104"), f.messages("L03").toString());
        assertTrue(f.messages("L06").get(0).contains("was updated"), "followers also notified");
        assertThrows(EventValidationException.class, () -> f.service.update(e.id(), "E02",
                new EventForm("Board games", "", "social", "2026-12-21T19:30", "Room 104", "0", "english")), "capacity below participants");

        f.service.cancel(e.id(), "E02");
        assertEquals(EventStatus.CANCELLED, e.status(), "cancelled");
        assertTrue(f.messages("L03").get(0).contains("has been cancelled") && f.messages("L06").get(0).contains("has been cancelled"), "all observers notified");
        assertThrows(EventNotJoinableException.class, () -> f.service.join(e.id(), "E01"), "UC3-E4 cancelled");
        assertFalse(f.service.search(null, null).contains(e), "cancelled events are not listed");

        Event later = f.service.create("E02", EventFixture.form("Movie night", "cultural", 6));
        f.now.set(f.now.get().plus(Duration.ofDays(20)));    // after 20 Dec 18:00
        assertThrows(EventNotJoinableException.class, () -> f.service.join(later.id(), "E01"), "UC3-E4 started");
    }

    @Test(id = "UC3-T06", covers = "UC3-A1 (a student who left is detached and receives nothing more)")
    void leftParticipantIsDetached() {
        EventFixture f = new EventFixture();
        Event e = f.service.create("L01", EventFixture.form("Hiking", "sports", 10));
        f.service.join(e.id(), "E04");
        f.service.leave(e.id(), "E04");
        f.service.update(e.id(), "L01", EventFixture.form("Hiking (new time)", "sports", 10));
        assertTrue(f.messages("E04").isEmpty(), "no update after leaving");
        assertThrows(InvalidEventActionException.class, () -> f.service.leave(e.id(), "E04"), "cannot leave twice");
    }

    @Test(id = "UC3-T07", covers = "UC3-A2 (follow and unfollow a category)")
    void followCategory() {
        EventFixture f = new EventFixture();
        f.service.followCategory("L02", EventCategory.CULTURAL);
        f.service.followCategory("L02", EventCategory.CULTURAL);                 // attached once only
        assertEquals(1, f.service.categorySubject(EventCategory.CULTURAL).observerCount(), "no duplicate observer");
        f.service.create("E03", EventFixture.form("Museum visit", "cultural", 8));
        f.service.create("E03", EventFixture.form("Basketball", "sports", 8));
        assertEquals(1, f.messages("L02").size(), "only the followed category: " + f.messages("L02"));
        f.service.unfollowCategory("L02", EventCategory.CULTURAL);
        f.service.create("E03", EventFixture.form("Concert", "cultural", 8));
        assertEquals(1, f.messages("L02").size(), "nothing after unfollowing");
        assertTrue(f.service.followedCategories("L02").isEmpty(), "no followed categories");
    }

    @Test(id = "UC3-T08", covers = "UC3-E5, NFR-R.4, Observer metrics (new channel = 1 class + attach, fault isolation, 0 lines in EventService)")
    void failingObserverDoesNotStopTheOthers() throws Exception {
        EventFixture f = new EventFixture();
        Event e = f.service.create("L01", EventFixture.form("Quiz night", "social", 10));
        List<EventChangeType> emailChannel = new ArrayList<>();
        EventObserver broken = c -> { throw new IllegalStateException("simulated push outage"); };
        EventObserver email = (EventChange c) -> emailChannel.add(c.type());    // a new channel, no change in EventService
        f.service.subject(e.id()).attach(broken);
        f.service.subject(e.id()).attach(email);
        f.service.join(e.id(), "E05");
        assertEquals(List.of(EventChangeType.PARTICIPANT_JOINED), emailChannel, "the observer after the broken one still received the change");
        assertEquals(1, f.messages("L01").size(), "the in-app notification was stored (UC3-E5)");
        String source = Files.readString(Path.of("src/main/java/com/sangreyoro/matching/business/event/EventService.java"));
        assertFalse(source.contains("notifications.save"), "EventService never writes a notification itself");
    }

    @Test(id = "UC3-T09", covers = "UC3-S5, FR-3.2 (search by category and language, soonest first)")
    void searchFiltersAndSorts() {
        EventFixture f = new EventFixture();
        Event b = f.service.create("L01", new EventForm("B", "", "language", "2026-12-22T10:00", "A", "5", "spanish"));
        Event a = f.service.create("L01", new EventForm("A", "", "language", "2026-12-21T10:00", "A", "5", "turkish, english"));
        Event c = f.service.create("L01", new EventForm("C", "", "sports", "2026-12-23T10:00", "A", "5", "english"));
        assertEquals(List.of(a, b, c), f.service.search(null, null), "all, soonest first");
        assertEquals(List.of(a, b), f.service.search(EventCategory.LANGUAGE, null), "by category");
        assertEquals(List.of(a, c), f.service.search(null, "English"), "by language, case ignored");
    }
}
