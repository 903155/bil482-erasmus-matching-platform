package com.sangreyoro.matching.business.registration;

import com.sangreyoro.matching.domain.StudentType;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * Registry of the concrete creators of the Factory Method (UC1-S6). UserService asks it for the creator of the
 * type the student selected, so it never needs an if/else on the student type.
 */
public final class StudentCreators {
    private final Map<StudentType, StudentCreator> creators = new EnumMap<>(StudentType.class);

    public static StudentCreators withDefaults() {
        return new StudentCreators().register(new ErasmusStudentCreator()).register(new LocalStudentCreator());
    }

    public StudentCreators register(StudentCreator creator) {
        creators.put(creator.type(), creator);
        return this;
    }

    public StudentCreator forType(StudentType type) {
        StudentCreator c = creators.get(type);
        if (c == null) throw new IllegalStateException("No creator registered for " + type);
        return c;
    }

    /** Parses the type typed in the form; unknown values become a field error in UserService (UC1-E5). */
    public static StudentType parseType(String value) {
        try {
            return StudentType.valueOf(RegistrationForm.text(value).toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
