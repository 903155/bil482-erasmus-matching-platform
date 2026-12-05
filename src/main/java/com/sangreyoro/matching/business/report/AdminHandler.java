package com.sangreyoro.matching.business.report;

import com.sangreyoro.matching.domain.Report;
import com.sangreyoro.matching.domain.ReportQueue;
import com.sangreyoro.matching.domain.ReportStatus;

/**
 * CHAIN OF RESPONSIBILITY – Concrete Handler 3, the last level (UC4-S6). Puts the report in the administrators'
 * queue as PENDING; an administrator deletes the content, suspends or bans the account, or dismisses the report.
 */
public class AdminHandler extends ReportHandler {

    @Override
    public String name() {
        return "Administrator level";
    }

    @Override
    public void handle(Report r) {
        r.placeIn(ReportQueue.ADMIN, ReportStatus.PENDING, name());
        r.log(name() + ": placed in the administrators' queue.");
    }
}
