package com.sangreyoro.matching.exception;

/** UC4-E2: users cannot report their own profile or their own events. */
public class OwnContentReportException extends MatchingException {
    private static final long serialVersionUID = 1L;

    public OwnContentReportException() {
        super("UC4-E2", "You cannot report your own content.");
    }

    @Override
    public int httpStatus() { return 403; }
}
