package com.sangreyoro.matching.business.registration;

import com.sangreyoro.matching.business.authentication.VerifiedIdentity;
import com.sangreyoro.matching.domain.Account;
import com.sangreyoro.matching.domain.Student;
import com.sangreyoro.matching.domain.StudentType;

import java.time.Instant;
import java.util.Map;

/**
 * FACTORY METHOD pattern – role: Concrete Creator for local students of the host university (UC1-S5, UC1-S6).
 * Local students study at the host university, so home and host university are the same and there is no
 * exchange period; their description is in Turkish by default.
 */
public class LocalStudentCreator extends StudentCreator {

    @Override
    public StudentType type() { return StudentType.LOCAL; }

    @Override
    public String idPrefix() { return "L"; }

    @Override
    protected void validateTypeSpecific(RegistrationForm f, Map<String, String> errors) {
        if (!RegistrationForm.text(f.exchangePeriod()).isEmpty())
            errors.put("exchangePeriod", "Only Erasmus students have an exchange period.");
    }

    @Override
    protected Student.Builder newProfile(String id, VerifiedIdentity identity, RegistrationForm f) {
        return Student.builder(id, identity.fullName(), StudentType.LOCAL)
                .description(descriptionLanguage(f, "tr"), RegistrationForm.text(f.description()));
    }

    @Override
    protected Account newAccount(String id, VerifiedIdentity identity, RegistrationForm f, Instant now) {
        String host = RegistrationForm.text(f.hostUniversity());
        if (host.isEmpty()) host = ErasmusStudentCreator.DEFAULT_HOST;
        return new Account(id, identity.email(), identity.institution(), identity.method(), identity.passwordHash(),
                host, host, "", now);
    }
}
