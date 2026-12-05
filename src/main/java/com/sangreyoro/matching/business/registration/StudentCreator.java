package com.sangreyoro.matching.business.registration;

import com.sangreyoro.matching.business.authentication.VerifiedIdentity;
import com.sangreyoro.matching.domain.Account;
import com.sangreyoro.matching.domain.LanguageLevel;
import com.sangreyoro.matching.domain.Student;
import com.sangreyoro.matching.domain.StudentType;
import com.sangreyoro.matching.exception.ProfileValidationException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * ============================================================================================
 * DESIGN PATTERN: FACTORY METHOD (creational) – role: Creator                [UC1-S6, UC1-S8]
 * --------------------------------------------------------------------------------------------
 * Intent:      define an interface for creating a new user, but let subclasses decide which kind of
 *              user (Erasmus or local) is created and which rules apply to it.
 * Motivation:  Erasmus and local students need different data (home university and exchange period
 *              only for Erasmus students), different defaults and different id series (E.., L..).
 *              Without the pattern, UserService would contain an if/else on the student type in every
 *              step (validation, profile, account), and a new type would change all of them.
 * Structure:   {@link #create} is the fixed algorithm: validate the common fields, validate the
 *              type-specific fields, then call the two FACTORY METHODS {@link #newProfile} and
 *              {@link #newAccount}, which each concrete creator implements.
 *              Concrete creators: {@link ErasmusStudentCreator}, {@link LocalStudentCreator}.
 * Improvement: UserService asks for "the creator of this type" and never checks the type itself.
 * Metrics:     - adding a student type (e.g. "PhD visitor") = 1 new creator class + 1 line in
 *                {@link StudentCreators#withDefaults()}; lines changed in UserService = 0;
 *              - if/else branches on the student type in UserService: 0 (test UC1-T01).
 * ============================================================================================
 */
public abstract class StudentCreator {
    /** Languages of the user interface; a description must be written in one of them (FR-1.3). */
    static final Set<String> UI_LANGUAGES = Set.of("en", "es", "tr");
    /** Time slots used by the matching filters (UC2-S2). */
    static final Set<String> AVAILABILITY = Set.of("mornings", "weekday-evenings", "weekends");
    static final int MAX_DESCRIPTION = 500;

    /** The type of student this creator builds. */
    public abstract StudentType type();

    /** First letter of the ids of this type, e.g. "E" for E01, E02 … */
    public abstract String idPrefix();

    /**
     * Template of the creation: validates everything, then delegates the construction to the factory methods.
     *
     * @param draft UC1-A2: a draft may be incomplete (no languages or hobbies yet) but must still be valid
     * @throws ProfileValidationException UC1-E5, with every invalid field
     */
    public final NewUser create(String id, VerifiedIdentity identity, RegistrationForm form, boolean draft, Instant now) {
        Map<String, String> errors = new LinkedHashMap<>();
        validateCommon(form, draft, errors);
        validateTypeSpecific(form, errors);
        if (!errors.isEmpty()) throw new ProfileValidationException(errors);

        Student.Builder profile = newProfile(id, identity, form);          // factory method 1
        fillCommonProfile(profile, form);
        return new NewUser(profile.build(), newAccount(id, identity, form, now));   // factory method 2
    }

    /**
     * Rebuilds the profile of an existing user with new data (FR-1.5, completing a draft of UC1-A2).
     * Same validation and factory method as {@link #create}; the account is not changed.
     */
    public final Student update(Student current, String fullName, RegistrationForm form, boolean draft) {
        Map<String, String> errors = new LinkedHashMap<>();
        validateCommon(form, draft, errors);
        validateTypeSpecific(form, errors);
        if (!errors.isEmpty()) throw new ProfileValidationException(errors);
        Student.Builder profile = newProfile(current.id(), new VerifiedIdentity(fullName, "", "", null, null), form);
        fillCommonProfile(profile, form);
        current.blockedIds().forEach(profile::blocks);   // blocked users are kept (FR-2.5)
        return profile.build();
    }

    // ------------------------------------------------------------------ factory methods (subclasses)

    /** FACTORY METHOD: creates the profile builder of the concrete student type with its defaults. */
    protected abstract Student.Builder newProfile(String id, VerifiedIdentity identity, RegistrationForm form);

    /** FACTORY METHOD: creates the account with the registration data of the concrete student type. */
    protected abstract Account newAccount(String id, VerifiedIdentity identity, RegistrationForm form, Instant now);

    /** Hook: rules that only apply to this student type. */
    protected abstract void validateTypeSpecific(RegistrationForm form, Map<String, String> errors);

    // ------------------------------------------------------------------ common part (UC1-S7, UC1-S8)

    private static void validateCommon(RegistrationForm f, boolean draft, Map<String, String> errors) {
        if (RegistrationForm.text(f.department()).isEmpty()) errors.put("department", "The department is required.");

        List<String> speaks = list(f.speaks());
        Map<String, LanguageLevel> learns = new LinkedHashMap<>();
        for (String pair : list(f.learns())) {
            String[] p = pair.split(":");
            LanguageLevel level = p.length == 2 ? parseLevel(p[1]) : null;
            if (level == null || p[0].isBlank()) {
                errors.put("learns", "Use language:level, for example turkish:A2 (levels A1 to C2).");
                break;
            }
            if (speaks.contains(p[0].trim().toLowerCase(Locale.ROOT))) {
                errors.put("learns", cap(p[0].trim()) + " is already one of your native languages.");
                break;
            }
            learns.put(p[0].trim().toLowerCase(Locale.ROOT), level);
        }
        if (!draft) {   // UC1-S8: a complete profile can be matched (FR-1.4)
            if (speaks.isEmpty()) errors.put("speaks", "Add at least one native language.");
            if (learns.isEmpty()) errors.putIfAbsent("learns", "Add at least one language to practise.");
            if (list(f.hobbies()).isEmpty() && list(f.sports()).isEmpty())
                errors.put("hobbies", "Add at least one hobby or sport.");
        }
        for (String slot : list(f.availability())) {
            if (!AVAILABILITY.contains(slot)) errors.put("availability", "Unknown time slot: " + slot + ".");
        }
        String lang = RegistrationForm.text(f.descriptionLanguage()).toLowerCase(Locale.ROOT);
        if (!lang.isEmpty() && !UI_LANGUAGES.contains(lang))
            errors.put("descriptionLanguage", "The description must be in English, Spanish or Turkish.");
        if (RegistrationForm.text(f.description()).length() > MAX_DESCRIPTION)
            errors.put("description", "The description can have at most " + MAX_DESCRIPTION + " characters.");
    }

    private static void fillCommonProfile(Student.Builder b, RegistrationForm f) {
        b.department(RegistrationForm.text(f.department()))
                .speaks(list(f.speaks()).toArray(String[]::new))
                .hobbies(list(f.hobbies()).toArray(String[]::new))
                .sports(list(f.sports()).toArray(String[]::new))
                .availableOn(list(f.availability()).toArray(String[]::new))
                .matchingEnabled(f.matchingEnabled());
        for (String pair : list(f.learns())) {
            String[] p = pair.split(":");
            b.learns(p[0], LanguageLevel.parse(p[1]));
        }
    }

    /** The description language chosen by the student, or the default of the concrete type. */
    protected static String descriptionLanguage(RegistrationForm f, String fallback) {
        String lang = RegistrationForm.text(f.descriptionLanguage()).toLowerCase(Locale.ROOT);
        return lang.isEmpty() ? fallback : lang;
    }

    static List<String> list(String field) {
        List<String> out = new ArrayList<>();
        for (String s : RegistrationForm.text(field).split(",")) {
            String v = s.trim().toLowerCase(Locale.ROOT);
            if (!v.isEmpty() && !out.contains(v)) out.add(v);
        }
        return out;
    }

    private static LanguageLevel parseLevel(String s) {
        try {
            LanguageLevel l = LanguageLevel.parse(s);
            return l == LanguageLevel.NATIVE ? null : l;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String cap(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
