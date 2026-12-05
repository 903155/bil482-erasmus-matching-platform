package com.sangreyoro.matching.business.report;

import com.sangreyoro.matching.data.ReportRepository;

import java.time.Clock;

/** Builds the standard moderation chain of UC4: automatic filter → moderator → administrator. */
public final class ModerationChain {
    private ModerationChain() {
    }

    /** @return the first handler of the chain */
    public static ReportHandler standard(ModerationActions actions, ReportRepository reports, Clock clock) {
        ReportHandler first = new AutomaticFilterHandler(actions, clock);
        first.linkWith(new ModeratorHandler(reports)).linkWith(new AdminHandler());
        return first;
    }
}
