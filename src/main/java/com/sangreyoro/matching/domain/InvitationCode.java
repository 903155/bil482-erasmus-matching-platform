package com.sangreyoro.matching.domain;

import java.time.Instant;

/** Single-use invitation code for students without eduroam (UC1-A1). */
public record InvitationCode(String code, Instant expiresAt, boolean used) {
    public boolean isExpired(Instant now) {
        return !now.isBefore(expiresAt);
    }

    public InvitationCode markUsed() {
        return new InvitationCode(code, expiresAt, true);
    }
}
