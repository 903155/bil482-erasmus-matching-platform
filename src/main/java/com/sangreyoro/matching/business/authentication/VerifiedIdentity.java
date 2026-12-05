package com.sangreyoro.matching.business.authentication;

import com.sangreyoro.matching.domain.AuthMethod;

/**
 * Identity returned after a successful verification (UC1-S4 or UC1-A1): name, e-mail and institution.
 * This is our own format; the format of the external eduroam service is translated by {@link EduroamAdapter}.
 *
 * @param passwordHash only for invitation-code registrations, null for eduroam
 */
public record VerifiedIdentity(String fullName, String email, String institution, AuthMethod method, String passwordHash) {
}
