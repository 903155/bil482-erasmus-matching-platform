package com.sangreyoro.matching.business.report;

import com.sangreyoro.matching.domain.Report;
import com.sangreyoro.matching.domain.ReportQueue;
import com.sangreyoro.matching.domain.ReportStatus;

/**
 * ============================================================================================
 * DESIGN PATTERN: CHAIN OF RESPONSIBILITY (behavioral) – role: Handler      [UC4-S3…S6, UC4-E4]
 * --------------------------------------------------------------------------------------------
 * Intent:      avoid coupling the sender of a report (ReportService) to the receiver that finally
 *              deals with it, by giving several handlers the chance to handle it. The report is passed
 *              along the chain until one handler takes responsibility.
 * Motivation:  a report can be solved automatically (clear banned words), by a moderator, or only by an
 *              administrator (serious or repeated cases). Writing these rules as nested if/else in
 *              ReportService would mix three levels of authority in one method, and adding a level
 *              (e.g. a "trusted community reviewer") would change it.
 * Structure:   AutomaticFilterHandler → ModeratorHandler → AdminHandler (built by {@link ModerationChain}).
 *              Each handler either handles the report (resolves it or keeps it in its queue for a person)
 *              or calls {@link #passToNext}. A moderator's "escalate" decision continues the same chain
 *              from the moderator's successor ({@link #escalate}).
 * Improvement: ReportService only knows the first handler. The order and the number of levels are
 *              configured in one place.
 * Metrics:     - adding a moderation level = 1 new handler class + 1 linkWith() call; lines changed in
 *                ReportService = 0 (test UC4-T08 inserts a new handler);
 *              - no report is ever lost: if no handler takes it, the end of the chain keeps it as PENDING
 *                in the administrators' queue (UC4-E4, test UC4-T08).
 * ============================================================================================
 */
public abstract class ReportHandler {
    private ReportHandler next;

    /** Sets the successor and returns it, so a chain is built as a.linkWith(b).linkWith(c). */
    public ReportHandler linkWith(ReportHandler next) {
        this.next = next;
        return next;
    }

    public ReportHandler next() {
        return next;
    }

    /** Short name written in the report trail and stored as "resolved by" / "held by". */
    public abstract String name();

    /** Handles the report or passes it on. */
    public abstract void handle(Report report);

    /** A person at this level escalates: the report continues with the next handler (UC4-S6). */
    public final void escalate(Report report) {
        passToNext(report);
    }

    protected final void passToNext(Report report) {
        if (next != null) {
            next.handle(report);
        } else {                                                        // UC4-E4: never discarded
            report.placeIn(ReportQueue.ADMIN, ReportStatus.PENDING, name());
            report.log("End of chain: no handler resolved the report – kept as PENDING in the administrators' queue (UC4-E4).");
        }
    }
}
