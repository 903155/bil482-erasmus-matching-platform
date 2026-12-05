package com.sangreyoro.matching.exception;

import java.util.Map;

/** UC1-E4: the invitation code does not exist, was already used or has expired. */
public class InvalidInvitationCodeException extends MatchingException {
    private static final long serialVersionUID = 1L;

    /** Why the code was rejected. */
    public enum Reason { UNKNOWN, USED, EXPIRED }

    private final Reason reason;

    public InvalidInvitationCodeException(String code, Reason reason) {
        super("UC1-E4", switch (reason) {
            case UNKNOWN -> "The invitation code " + code + " does not exist.";
            case USED -> "The invitation code " + code + " has already been used.";
            case EXPIRED -> "The invitation code " + code + " has expired.";
        } + " Please enter another code.");
        this.reason = reason;
    }

    public Reason reason() { return reason; }

    @Override
    public int httpStatus() { return 400; }

    @Override
    public Map<String, Object> details() {
        return Map.of("reason", reason.name());
    }
}
