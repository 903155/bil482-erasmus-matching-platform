package com.sangreyoro.matching.exception;

import java.util.Map;

/**
 * UC1-E1: eduroam rejected the credentials. After three failed attempts the system suggests registering
 * with an invitation code (UC1-A1), so the exception tells the client how many attempts have failed.
 */
public class InvalidCredentialsException extends MatchingException {
    private static final long serialVersionUID = 1L;
    public static final int MAX_ATTEMPTS = 3;

    private final int failedAttempts;

    public InvalidCredentialsException(int failedAttempts) {
        super("UC1-E1", failedAttempts >= MAX_ATTEMPTS
                ? "Invalid eduroam credentials (" + failedAttempts + " failed attempts). You can register with an invitation code instead."
                : "Invalid eduroam credentials. Please check your username and password.");
        this.failedAttempts = failedAttempts;
    }

    public int failedAttempts() { return failedAttempts; }

    public boolean suggestInvitation() { return failedAttempts >= MAX_ATTEMPTS; }

    @Override
    public int httpStatus() { return 401; }

    @Override
    public Map<String, Object> details() {
        return Map.of("failedAttempts", failedAttempts, "suggestInvitation", suggestInvitation());
    }
}
