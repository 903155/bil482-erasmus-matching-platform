package com.sangreyoro.matching.business.report;

import com.sangreyoro.matching.domain.ReportTarget;

import java.util.Optional;

/**
 * What the moderation chain can read and do on the platform (UC4-S4…S6). The handlers depend on this interface
 * only, so they do not know how profiles and events are stored and can be tested with any implementation.
 */
public interface ModerationActions {
    /** Owner of the content (the reported user), or empty if the content does not exist. */
    Optional<String> ownerOf(ReportTarget type, String targetId);

    /** Name shown to moderators: the profile's name or the event's title. */
    String titleOf(ReportTarget type, String targetId);

    /** Text the automatic filter checks: profile description or event title and description. */
    String textOf(ReportTarget type, String targetId);

    /** Hides the content: a profile disappears from matching, an event from the event list. */
    void hide(ReportTarget type, String targetId);

    /** Suspends or bans a user: the profile is no longer shown to anybody (login is out of scope). */
    void blockAccount(String userId);
}
