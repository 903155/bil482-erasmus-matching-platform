package com.sangreyoro.matching;

import com.sangreyoro.matching.business.authentication.EduroamAdapter;
import com.sangreyoro.matching.business.authentication.MockEduroamRadiusClient;
import com.sangreyoro.matching.business.registration.RegistrationForm;
import com.sangreyoro.matching.business.registration.StudentCreators;
import com.sangreyoro.matching.business.registration.UserService;
import com.sangreyoro.matching.data.InMemoryAccountRepository;
import com.sangreyoro.matching.data.InMemoryInvitationCodeRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Builds the UC1 object graph for tests on top of the UC2 {@link Fixture} (same student repository, so a
 * registered student can be matched at once). The clock can be moved forward to test token expiry.
 */
final class RegistrationFixture {
    final Fixture uc2 = new Fixture();
    final MockEduroamRadiusClient eduroam = new MockEduroamRadiusClient();
    final InMemoryAccountRepository accounts = new InMemoryAccountRepository();
    final InMemoryInvitationCodeRepository codes = InMemoryInvitationCodeRepository.withDemoCodes();
    final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-12-05T10:00:00Z"));
    final Clock clock = new Clock() {
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now.get(); }
    };
    final UserService service = new UserService(uc2.users, accounts, codes, new EduroamAdapter(eduroam),
            StudentCreators.withDefaults(), clock);

    /** A complete Erasmus profile; tests change single fields with the record's copy helpers below. */
    static RegistrationForm erasmusForm() {
        return new RegistrationForm("ERASMUS", "Computer Engineering", "Universidad de Zaragoza", "", "Fall 2026",
                "spanish", "turkish:A2, english:C1", "photography, cooking", "running", "weekends,weekday-evenings",
                "es", "Me encanta la fotografía.", true);
    }

    static RegistrationForm localForm() {
        return new RegistrationForm("LOCAL", "Computer Engineering", "", "", "",
                "turkish", "spanish:B1", "cooking, board games", "football", "weekends", "", "", true);
    }

    static RegistrationForm draftForm() {
        return new RegistrationForm("ERASMUS", "Economics", "Technische Universität München", "", "Spring 2027",
                "german", "", "", "", "", "", "", true);
    }
}
