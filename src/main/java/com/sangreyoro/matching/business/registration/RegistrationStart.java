package com.sangreyoro.matching.business.registration;

import com.sangreyoro.matching.domain.AuthMethod;

import java.time.Instant;

/**
 * Result of the identity step (UC1-S4 or UC1-A1): a short-lived token that the student sends back with the
 * profile data (UC1-S5…S9), and the verified identity shown on the screen.
 */
public record RegistrationStart(String token, String fullName, String email, String institution, AuthMethod method,
                                Instant expiresAt) {
}
