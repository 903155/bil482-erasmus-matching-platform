package com.sangreyoro.matching.exception;

/**
 * Data validation rule DV-08: the registration token from UC1-S4 / UC1-A1 is unknown or older than
 * 15 minutes, so the student has to verify the identity again.
 */
public class RegistrationExpiredException extends MatchingException {
    private static final long serialVersionUID = 1L;

    public RegistrationExpiredException() {
        super("DV-08", "Your registration session has expired. Please verify your identity again.");
    }

    @Override
    public int httpStatus() { return 401; }
}
