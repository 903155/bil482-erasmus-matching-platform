package com.sangreyoro.matching.data;

import com.sangreyoro.matching.domain.InvitationCode;

import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory invitation codes. {@link #withDemoCodes()} creates the codes used in the demo and the test report:
 * WELCOME-2026 and BUDDY-4821 (valid until 30 June 2027) and SPRING-2025 (expired, for UC1-E4).
 */
public class InMemoryInvitationCodeRepository implements InvitationCodeRepository {
    private final Map<String, InvitationCode> codes = new ConcurrentHashMap<>();

    public static InMemoryInvitationCodeRepository withDemoCodes() {
        InMemoryInvitationCodeRepository r = new InMemoryInvitationCodeRepository();
        Instant endOfYear = Instant.parse("2027-06-30T23:59:59Z");
        r.save(new InvitationCode("WELCOME-2026", endOfYear, false));
        r.save(new InvitationCode("BUDDY-4821", endOfYear, false));
        r.save(new InvitationCode("SPRING-2025", Instant.parse("2025-06-30T23:59:59Z"), false));
        return r;
    }

    @Override
    public Optional<InvitationCode> find(String code) {
        return code == null ? Optional.empty() : Optional.ofNullable(codes.get(code.trim().toUpperCase(Locale.ROOT)));
    }

    @Override
    public void save(InvitationCode code) {
        codes.put(code.code().toUpperCase(Locale.ROOT), code);
    }
}
