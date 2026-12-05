package com.sangreyoro.matching.business.authentication;

import com.sangreyoro.matching.exception.AuthenticationUnavailableException;
import com.sangreyoro.matching.exception.InvalidCredentialsException;

/**
 * ADAPTER pattern – role: Target. The only authentication interface the Business Layer knows (UC1-S4).
 * UserService depends on this interface, never on the external eduroam service.
 */
public interface AuthenticationProvider {
    /**
     * Verifies institutional credentials and returns the identity of the student.
     *
     * @throws InvalidCredentialsException        if the credentials are rejected (UC1-E1)
     * @throws AuthenticationUnavailableException if the service does not answer (UC1-E2)
     */
    VerifiedIdentity authenticate(String username, String password);
}
