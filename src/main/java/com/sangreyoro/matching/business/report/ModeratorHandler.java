package com.sangreyoro.matching.business.report;

import com.sangreyoro.matching.data.ReportRepository;
import com.sangreyoro.matching.domain.ModerationDecision;
import com.sangreyoro.matching.domain.Report;
import com.sangreyoro.matching.domain.ReportQueue;
import com.sangreyoro.matching.domain.ReportReason;
import com.sangreyoro.matching.domain.ReportStatus;

/**
 * CHAIN OF RESPONSIBILITY – Concrete Handler 2 (UC4-S5). Puts the report in the moderators' queue, where a
 * moderator dismisses it, hides the content, warns the user or escalates it. A serious and repeated case
 * (harassment by a user who already had {@value #REPEAT_LIMIT} or more actions taken against them) is not for a
 * moderator: it is passed straight on to the administrators (UC4-S6).
 */
public class ModeratorHandler extends ReportHandler {
    static final int REPEAT_LIMIT = 2;
    private final ReportRepository reports;

    public ModeratorHandler(ReportRepository reports) {
        this.reports = reports;
    }

    @Override
    public String name() {
        return "Moderator level";
    }

    @Override
    public void handle(Report r) {
        long earlier = reports.findAll().stream()
                .filter(o -> !o.id().equals(r.id()) && o.reportedUserId().equals(r.reportedUserId()))
                .filter(o -> o.status() == ReportStatus.RESOLVED && o.decision() != ModerationDecision.DISMISS)
                .count();
        if (r.reason() == ReportReason.HARASSMENT && earlier >= REPEAT_LIMIT) {
            r.log(name() + ": serious and repeated case (" + earlier + " earlier actions against this user) → passed to the administrators.");
            passToNext(r);
        } else {
            r.placeIn(ReportQueue.MODERATOR, ReportStatus.OPEN, name());
            r.log(name() + ": placed in the moderators' queue.");
        }
    }
}
