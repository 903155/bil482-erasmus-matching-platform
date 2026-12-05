package com.sangreyoro.matching.business.registration;

import com.sangreyoro.matching.business.authentication.VerifiedIdentity;
import com.sangreyoro.matching.domain.Account;
import com.sangreyoro.matching.domain.Student;
import com.sangreyoro.matching.domain.StudentType;

import java.time.Instant;
import java.util.Map;

/**
 * FACTORY METHOD pattern – role: Concrete Creator for incoming Erasmus students (UC1-S5, UC1-S6).
 * Erasmus students must give their home university and exchange period; their description is in English
 * by default, and the host university is the platform's university unless they say otherwise.
 */
public class ErasmusStudentCreator extends StudentCreator {
    static final String DEFAULT_HOST = "TOBB ETÜ";

    @Override
    public StudentType type() { return StudentType.ERASMUS; }

    @Override
    public String idPrefix() { return "E"; }

    @Override
    protected void validateTypeSpecific(RegistrationForm f, Map<String, String> errors) {
        if (RegistrationForm.text(f.homeUniversity()).isEmpty())
            errors.put("homeUniversity", "Erasmus students must enter their home university.");
        if (RegistrationForm.text(f.exchangePeriod()).isEmpty())
            errors.put("exchangePeriod", "Erasmus students must enter their exchange period (e.g. Fall 2026).");
    }

    @Override
    protected Student.Builder newProfile(String id, VerifiedIdentity identity, RegistrationForm f) {
        return Student.builder(id, identity.fullName(), StudentType.ERASMUS)
                .description(descriptionLanguage(f, "en"), RegistrationForm.text(f.description()));
    }

    @Override
    protected Account newAccount(String id, VerifiedIdentity identity, RegistrationForm f, Instant now) {
        String host = RegistrationForm.text(f.hostUniversity());
        return new Account(id, identity.email(), identity.institution(), identity.method(), identity.passwordHash(),
                RegistrationForm.text(f.homeUniversity()), host.isEmpty() ? DEFAULT_HOST : host,
                RegistrationForm.text(f.exchangePeriod()), now);
    }
}
