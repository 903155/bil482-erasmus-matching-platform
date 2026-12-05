package com.sangreyoro.matching.exception;

/** UC1-E2: the eduroam service did not answer (time-out or error). No account is created. */
public class AuthenticationUnavailableException extends MatchingException {
    private static final long serialVersionUID = 1L;

    public AuthenticationUnavailableException(String message) {
        super("UC1-E2", message);
    }

    @Override
    public int httpStatus() { return 503; }
}
