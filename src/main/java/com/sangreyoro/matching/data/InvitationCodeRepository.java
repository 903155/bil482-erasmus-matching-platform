package com.sangreyoro.matching.data;

import com.sangreyoro.matching.domain.InvitationCode;

import java.util.Optional;

/** Data Access Layer interface for the invitation codes of UC1-A1. */
public interface InvitationCodeRepository {
    Optional<InvitationCode> find(String code);

    void save(InvitationCode code);
}
