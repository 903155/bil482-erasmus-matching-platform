package com.sangreyoro.matching.exception;

/** UC4-E1: the same user already reported the same content and that report is still open. */
public class DuplicateReportException extends MatchingException {
    private static final long serialVersionUID = 1L;

    public DuplicateReportException() {
        super("UC4-E1", "You have already reported this content. We are still reviewing your report.");
    }

    @Override
    public int httpStatus() { return 409; }
}
