package com.sangreyoro.matching.exception;

import java.util.Map;

/** UC1-E3: the verified e-mail is already registered; the client sends the student to the login. */
public class AccountAlreadyExistsException extends MatchingException {
    private static final long serialVersionUID = 1L;

    private final String studentId;

    public AccountAlreadyExistsException(String email, String studentId) {
        super("UC1-E3", "An account with the e-mail " + email + " already exists. Please log in.");
        this.studentId = studentId;
    }

    public String studentId() { return studentId; }

    @Override
    public int httpStatus() { return 409; }

    @Override
    public Map<String, Object> details() {
        return Map.of("studentId", studentId);
    }
}
