package com.sangreyoro.matching.exception;

/** Data validation rule DV-11: the report or the reported content does not exist. */
public class ReportNotFoundException extends MatchingException {
    private static final long serialVersionUID = 1L;

    public ReportNotFoundException(String what) {
        super("DV-11", what + " not found.");
    }

    @Override
    public int httpStatus() { return 404; }
}
