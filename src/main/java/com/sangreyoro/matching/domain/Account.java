package com.sangreyoro.matching.domain;

import java.time.Instant;

/**
 * Account of a registered student (UC1-S9). The matching profile is the {@link Student}; the account keeps
 * the verified identity and the data that only registration needs. Both share the same id.
 *
 * @param passwordHash   salted SHA-256 hash, only for invitation-code accounts (UC1-A1); null for eduroam
 * @param exchangePeriod only for Erasmus students (UC1-S5), empty for local students
 */
public record Account(String studentId, String email, String institution, AuthMethod authMethod, String passwordHash,
                      String homeUniversity, String hostUniversity, String exchangePeriod, Instant createdAt) {
}
