package com.sangreyoro.matching.business.authentication;

import com.sangreyoro.matching.domain.AuthMethod;
import com.sangreyoro.matching.exception.AuthenticationUnavailableException;
import com.sangreyoro.matching.exception.InvalidCredentialsException;

import java.util.Arrays;
import java.util.Locale;

/**
 * ============================================================================================
 * DESIGN PATTERN: ADAPTER (structural) – role: Adapter                       [UC1-S4, UC1-E2]
 * --------------------------------------------------------------------------------------------
 * Intent:      convert the interface of the external eduroam (RADIUS) service into the
 *              {@link AuthenticationProvider} interface that UserService expects.
 * Motivation:  eduroam wants a realm-qualified user name ("user@realm") and a char[] secret, and
 *              answers with reply codes and federation attribute names instead of an identity object
 *              and exceptions. We cannot change that interface, and in this project the service is a
 *              mock that will later be replaced by the real federation.
 * What it adapts:
 *              - "deniz.aydin" → "deniz.aydin@etu.edu.tr" (the host realm is added when missing);
 *              - String password → char[] secret, which is wiped after the call;
 *              - ACCESS_ACCEPT + attributes → {@link VerifiedIdentity};
 *              - ACCESS_REJECT → {@link InvalidCredentialsException} (UC1-E1);
 *              - TIMEOUT → {@link AuthenticationUnavailableException} (UC1-E2).
 * Improvement: all knowledge about eduroam lives in this one class; UserService and its tests use the
 *              Target interface and can run with any provider (the same idea as the TranslationAdapter
 *              of UC2-A2).
 * Metrics:     - classes that depend on the eduroam interface: 1 (this adapter);
 *              - classes to change when the real federation replaces the mock: 1 (this adapter)
 *                + 1 line in MatchingApplication; lines changed in UserService: 0 (test UC1-T02).
 * ============================================================================================
 */
public class EduroamAdapter implements AuthenticationProvider {
    /** Realm of the host university, added to user names typed without "@". */
    public static final String HOST_REALM = "etu.edu.tr";

    private final MockEduroamRadiusClient radius;

    public EduroamAdapter(MockEduroamRadiusClient radius) {
        this.radius = radius;
    }

    @Override
    public VerifiedIdentity authenticate(String username, String password) {
        String user = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        if (!user.isEmpty() && !user.contains("@")) user = user + "@" + HOST_REALM;
        char[] secret = password == null ? new char[0] : password.toCharArray();
        RadiusReply reply;
        try {
            reply = radius.sendAccessRequest(user, secret);   // our call → the adaptee's call
        } finally {
            Arrays.fill(secret, '\0');                         // the password is not kept in memory
        }
        return switch (reply.code()) {                         // the adaptee's answer → our model
            case ACCESS_ACCEPT -> new VerifiedIdentity(
                    reply.attributes().getOrDefault("displayName", user),
                    reply.attributes().getOrDefault("mail", user).toLowerCase(Locale.ROOT),
                    reply.attributes().getOrDefault("schacHomeOrganization", ""),
                    AuthMethod.EDUROAM, null);
            case ACCESS_REJECT -> throw new InvalidCredentialsException(1);   // UserService counts the attempts
            case TIMEOUT -> throw new AuthenticationUnavailableException(
                    "eduroam is not available right now. You can register with an invitation code or try again later.");
        };
    }
}
