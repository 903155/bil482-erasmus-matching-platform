package com.sangreyoro.matching;

import com.sangreyoro.matching.business.authentication.EduroamAdapter;
import com.sangreyoro.matching.business.authentication.MockEduroamRadiusClient;
import com.sangreyoro.matching.business.authentication.VerifiedIdentity;
import com.sangreyoro.matching.business.registration.ErasmusStudentCreator;
import com.sangreyoro.matching.business.registration.LocalStudentCreator;
import com.sangreyoro.matching.business.registration.NewUser;
import com.sangreyoro.matching.business.registration.RegistrationForm;
import com.sangreyoro.matching.business.registration.RegistrationStart;
import com.sangreyoro.matching.business.registration.StudentCreators;
import com.sangreyoro.matching.business.registration.UserService;
import com.sangreyoro.matching.domain.AuthMethod;
import com.sangreyoro.matching.domain.LanguageLevel;
import com.sangreyoro.matching.domain.MatchCandidate;
import com.sangreyoro.matching.domain.MatchCriterion;
import com.sangreyoro.matching.domain.MatchFilter;
import com.sangreyoro.matching.domain.Student;
import com.sangreyoro.matching.domain.StudentType;
import com.sangreyoro.matching.exception.AccountAlreadyExistsException;
import com.sangreyoro.matching.exception.AuthenticationUnavailableException;
import com.sangreyoro.matching.exception.IncompleteProfileException;
import com.sangreyoro.matching.exception.InvalidCredentialsException;
import com.sangreyoro.matching.exception.InvalidInvitationCodeException;
import com.sangreyoro.matching.exception.ProfileValidationException;
import com.sangreyoro.matching.exception.RegistrationExpiredException;
import com.sangreyoro.matching.testkit.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static com.sangreyoro.matching.testkit.Assert.assertEquals;
import static com.sangreyoro.matching.testkit.Assert.assertFalse;
import static com.sangreyoro.matching.testkit.Assert.assertThrows;
import static com.sangreyoro.matching.testkit.Assert.assertTrue;

/** Tests of UC1 "Register & Create Profile": Factory Method, Adapter, main flow, alternatives and exceptions. */
public class RegistrationTest {

    @Test(id = "UC1-T01", covers = "UC1-S6, FR-1.2, Factory Method pattern (correct type, 0 type checks in UserService)")
    void factoryMethodCreatesTheRightUserType() throws Exception {
        VerifiedIdentity who = new VerifiedIdentity("Lucía Martín", "lucia@unizar.es", "Universidad de Zaragoza", AuthMethod.EDUROAM, null);
        Instant now = Instant.parse("2026-12-05T10:00:00Z");
        StudentCreators creators = StudentCreators.withDefaults();

        NewUser erasmus = creators.forType(StudentType.ERASMUS).create("E99", who, RegistrationFixture.erasmusForm(), false, now);
        assertTrue(creators.forType(StudentType.ERASMUS) instanceof ErasmusStudentCreator, "ERASMUS → ErasmusStudentCreator");
        assertEquals(StudentType.ERASMUS, erasmus.profile().type(), "Erasmus profile");
        assertEquals("Fall 2026", erasmus.account().exchangePeriod(), "exchange period kept in the account");
        assertEquals("TOBB ETÜ", erasmus.account().hostUniversity(), "default host university");
        assertEquals(LanguageLevel.A2, erasmus.profile().learningLanguages().get("turkish"), "language level parsed");

        NewUser local = creators.forType(StudentType.LOCAL).create("L99", who, RegistrationFixture.localForm(), false, now);
        assertTrue(creators.forType(StudentType.LOCAL) instanceof LocalStudentCreator, "LOCAL → LocalStudentCreator");
        assertEquals(StudentType.LOCAL, local.profile().type(), "local profile");
        assertEquals("tr", local.profile().descriptionLanguage(), "local default description language");
        assertEquals("", local.account().exchangePeriod(), "no exchange period for local students");

        // Type-specific rules live in the concrete creators: an Erasmus student without home university fails.
        RegistrationForm f = RegistrationFixture.erasmusForm();
        RegistrationForm noHome = new RegistrationForm(f.type(), f.department(), "", f.hostUniversity(), f.exchangePeriod(),
                f.speaks(), f.learns(), f.hobbies(), f.sports(), f.availability(), f.descriptionLanguage(), f.description(), true);
        ProfileValidationException e = assertThrows(ProfileValidationException.class,
                () -> creators.forType(StudentType.ERASMUS).create("E98", who, noHome, false, now), "home university required");
        assertTrue(e.fieldErrors().containsKey("homeUniversity"), "field homeUniversity reported");

        // Metric: UserService contains no branch on the student type.
        String source = Files.readString(Path.of("src/main/java/com/sangreyoro/matching/business/registration/UserService.java"));
        assertFalse(source.contains("StudentType.ERASMUS") || source.contains("StudentType.LOCAL"),
                "UserService never checks a concrete student type");
    }

    @Test(id = "UC1-T02", covers = "UC1-S4, UC1-E1, UC1-E2, Adapter pattern (RADIUS reply → identity / exceptions)")
    void eduroamAdapterTranslatesTheExternalInterface() {
        MockEduroamRadiusClient radius = new MockEduroamRadiusClient();
        EduroamAdapter adapter = new EduroamAdapter(radius);

        VerifiedIdentity id = adapter.authenticate("Deniz.Aydin", "tobb2026");   // realm added, case ignored
        assertEquals("Deniz Aydın", id.fullName(), "displayName → fullName");
        assertEquals("deniz.aydin@etu.edu.tr", id.email(), "mail → email");
        assertEquals("TOBB ETÜ", id.institution(), "schacHomeOrganization → institution");
        assertEquals(AuthMethod.EDUROAM, id.method(), "method");

        assertThrows(InvalidCredentialsException.class, () -> adapter.authenticate("deniz.aydin", "wrong"), "ACCESS_REJECT → UC1-E1");
        radius.setOnline(false);
        AuthenticationUnavailableException e = assertThrows(AuthenticationUnavailableException.class,
                () -> adapter.authenticate("deniz.aydin", "tobb2026"), "TIMEOUT → UC1-E2");
        assertEquals("UC1-E2", e.flowId(), "flow id");
        assertEquals(3, radius.calls(), "every call went through the adaptee");
    }

    @Test(id = "UC1-T03", covers = "AT-UC1-01, UC1-S1..S10, FR-1.1, FR-1.3, registered student can be matched (UC2)")
    void eduroamRegistrationCreatesAMatchableStudent() {
        RegistrationFixture f = new RegistrationFixture();
        RegistrationStart start = f.service.startWithEduroam("lucia.martin@unizar.es", "erasmus2026");
        assertEquals("Lucía Martín", start.fullName(), "identity shown at UC1-S4");

        NewUser u = f.service.complete(start.token(), RegistrationFixture.erasmusForm(), false);
        assertEquals("E08", u.profile().id(), "next free Erasmus id after E01..E07");
        assertTrue(u.profile().isProfileComplete(), "complete profile");
        assertEquals(u.profile(), f.uc2.users.findById("E08").orElseThrow(), "profile stored (UC1-S9)");
        assertEquals("lucia.martin@unizar.es", f.accounts.findByStudentId("E08").orElseThrow().email(), "account stored (UC1-S9)");

        List<MatchCandidate> found = f.uc2.service.findMatches("E08", MatchCriterion.LANGUAGE_EXCHANGE, MatchFilter.none());
        assertFalse(found.isEmpty(), "UC1-S10 → UC2: the new student finds matches at once");
        assertTrue(f.uc2.service.findMatches("L01", MatchCriterion.LANGUAGE_EXCHANGE, MatchFilter.none()).stream()
                .anyMatch(c -> c.student().id().equals("E08")), "and is shown to local students");
    }

    @Test(id = "UC1-T04", covers = "UC1-E1 (three failed attempts suggest the invitation code), UC1-E2")
    void failedAttemptsAreCountedAndOutageIsReported() {
        RegistrationFixture f = new RegistrationFixture();
        for (int i = 1; i <= 3; i++) {
            InvalidCredentialsException e = assertThrows(InvalidCredentialsException.class,
                    () -> f.service.startWithEduroam("selin.koc", "bad-password"), "attempt rejected");
            assertEquals(i, e.failedAttempts(), "attempt counter");
            assertEquals(i >= 3, e.suggestInvitation(), "invitation code suggested from the 3rd attempt");
        }
        f.service.startWithEduroam("selin.koc", "tobb2026");   // success resets the counter
        InvalidCredentialsException again = assertThrows(InvalidCredentialsException.class,
                () -> f.service.startWithEduroam("selin.koc", "bad-password"), "rejected again");
        assertEquals(1, again.failedAttempts(), "counter reset after a successful login");

        f.eduroam.setOnline(false);
        assertThrows(AuthenticationUnavailableException.class, () -> f.service.startWithEduroam("selin.koc", "tobb2026"), "UC1-E2");
        assertTrue(f.accounts.findByEmail("selin.koc@etu.edu.tr").isEmpty(), "no account created");
    }

    @Test(id = "UC1-T05", covers = "UC1-A1, UC1-E4, password stored as salted hash")
    void invitationCodeRegistration() {
        RegistrationFixture f = new RegistrationFixture();
        RegistrationStart s = f.service.startWithInvitation("welcome-2026", "Ana Costa", "Ana.Costa@uc.pt", "secret-123");
        NewUser u = f.service.complete(s.token(), RegistrationFixture.erasmusForm(), false);
        assertEquals(AuthMethod.INVITATION_CODE, u.account().authMethod(), "auth method");
        assertEquals("ana.costa@uc.pt", u.account().email(), "e-mail normalised");
        assertFalse(u.account().passwordHash().contains("secret-123"), "password not stored in clear text");
        assertTrue(UserService.passwordMatches("secret-123", u.account().passwordHash()), "hash verifies the password");
        assertTrue(f.codes.find("WELCOME-2026").orElseThrow().used(), "code marked as used");

        InvalidInvitationCodeException used = assertThrows(InvalidInvitationCodeException.class,
                () -> f.service.startWithInvitation("WELCOME-2026", "Other", "other@uc.pt", "secret-123"), "used code");
        assertEquals(InvalidInvitationCodeException.Reason.USED, used.reason(), "reason USED");
        InvalidInvitationCodeException expired = assertThrows(InvalidInvitationCodeException.class,
                () -> f.service.startWithInvitation("SPRING-2025", "Other", "other@uc.pt", "secret-123"), "expired code");
        assertEquals(InvalidInvitationCodeException.Reason.EXPIRED, expired.reason(), "reason EXPIRED");
        InvalidInvitationCodeException unknown = assertThrows(InvalidInvitationCodeException.class,
                () -> f.service.startWithInvitation("NOPE-1", "Other", "other@uc.pt", "secret-123"), "unknown code");
        assertEquals(InvalidInvitationCodeException.Reason.UNKNOWN, unknown.reason(), "reason UNKNOWN");
        ProfileValidationException weak = assertThrows(ProfileValidationException.class,
                () -> f.service.startWithInvitation("BUDDY-4821", "Other", "not-an-email", "short"), "bad e-mail and password");
        assertTrue(weak.fieldErrors().containsKey("email") && weak.fieldErrors().containsKey("password"), weak.fieldErrors().toString());
    }

    @Test(id = "UC1-T06", covers = "UC1-E3 (account already exists)")
    void sameEmailCannotRegisterTwice() {
        RegistrationFixture f = new RegistrationFixture();
        RegistrationStart first = f.service.startWithEduroam("tom.becker@tum.de", "erasmus2026");
        RegistrationStart second = f.service.startWithEduroam("tom.becker@tum.de", "erasmus2026");   // both started
        NewUser u = f.service.complete(first.token(), RegistrationFixture.erasmusForm(), false);
        AccountAlreadyExistsException e = assertThrows(AccountAlreadyExistsException.class,
                () -> f.service.complete(second.token(), RegistrationFixture.erasmusForm(), false), "second completion");
        assertEquals(u.profile().id(), e.studentId(), "points to the existing account for the login");
        assertThrows(AccountAlreadyExistsException.class,
                () -> f.service.startWithEduroam("TOM.BECKER@tum.de", "erasmus2026"), "checked again at UC1-S4");
    }

    @Test(id = "UC1-T07", covers = "UC1-S8, UC1-E5 (every invalid field reported, nothing stored), DV-08")
    void invalidProfileIsRejectedWithAllFields() {
        RegistrationFixture f = new RegistrationFixture();
        RegistrationStart s = f.service.startWithEduroam("deniz.aydin", "tobb2026");
        RegistrationForm bad = new RegistrationForm("LOCAL", "", "", "", "Fall 2026", "", "turkish:Z9", "", "",
                "sometimes", "de", "x".repeat(501), true);
        ProfileValidationException e = assertThrows(ProfileValidationException.class,
                () -> f.service.complete(s.token(), bad, false), "UC1-E5");
        assertEquals(List.of("department", "learns", "speaks", "hobbies", "availability", "descriptionLanguage", "description", "exchangePeriod"),
                List.copyOf(e.fieldErrors().keySet()), "all invalid fields at once");
        assertEquals(14, f.uc2.users.findAll().size(), "nothing stored");

        RegistrationForm noType = new RegistrationForm("PROFESSOR", "x", "", "", "", "turkish", "english:B1", "music", "", "", "", "", true);
        assertTrue(assertThrows(ProfileValidationException.class, () -> f.service.complete(s.token(), noType, false), "type")
                .fieldErrors().containsKey("type"), "unknown student type");

        f.service.complete(s.token(), RegistrationFixture.localForm(), false);   // the same token still works after errors
        assertThrows(RegistrationExpiredException.class,
                () -> f.service.complete(s.token(), RegistrationFixture.localForm(), false), "a token is used once");
        RegistrationStart late = f.service.startWithEduroam("selin.koc", "tobb2026");
        f.now.set(f.now.get().plus(Duration.ofMinutes(16)));
        assertThrows(RegistrationExpiredException.class,
                () -> f.service.complete(late.token(), RegistrationFixture.localForm(), false), "DV-08 token older than 15 min");
    }

    @Test(id = "UC1-T08", covers = "UC1-A2 (save draft), FR-1.4, UC2-E1, FR-1.5 (edit profile)")
    void draftIsExcludedFromMatchingUntilCompleted() {
        RegistrationFixture f = new RegistrationFixture();
        RegistrationStart s = f.service.startWithEduroam("tom.becker@tum.de", "erasmus2026");
        assertThrows(ProfileValidationException.class,
                () -> f.service.complete(s.token(), RegistrationFixture.draftForm(), false), "incomplete profile is not accepted as final");
        NewUser draft = f.service.complete(s.token(), RegistrationFixture.draftForm(), true);
        assertFalse(draft.profile().isProfileComplete(), "draft stored as incomplete");
        assertTrue(f.accounts.findByStudentId(draft.profile().id()).isPresent(), "the account exists (UC1-A2)");

        String id = draft.profile().id();
        assertThrows(IncompleteProfileException.class,
                () -> f.uc2.service.findMatches(id, MatchCriterion.HOBBIES, MatchFilter.none()), "UC2-E1 for the draft");
        assertFalse(f.uc2.service.findMatches("L01", MatchCriterion.LANGUAGE_EXCHANGE, MatchFilter.none()).stream()
                .anyMatch(c -> c.student().id().equals(id)), "a draft is never shown as a candidate (FR-1.4)");

        Student done = f.service.updateProfile(id, RegistrationFixture.erasmusForm(), false);
        assertTrue(done.isProfileComplete(), "profile completed later");
        assertEquals(StudentType.ERASMUS, done.type(), "the student type does not change");
        assertEquals("Tom Becker", done.name(), "the verified name does not change");
        assertFalse(f.uc2.service.findMatches(id, MatchCriterion.LANGUAGE_EXCHANGE, MatchFilter.none()).isEmpty(),
                "after completion the student can search");
    }

    @Test(id = "UC1-T09", covers = "NFR-R (parallel registrations get unique ids), UC1-S9")
    void parallelRegistrationsGetUniqueIds() throws Exception {
        RegistrationFixture f = new RegistrationFixture();
        int n = 20;
        List<String> tokens = new java.util.ArrayList<>();
        for (int i = 0; i < n; i++) {
            f.eduroam.addAccount("student" + i + "@uni.eu", "pw", "Student " + i, "Uni");
            tokens.add(f.service.startWithEduroam("student" + i + "@uni.eu", "pw").token());
        }
        List<Thread> threads = new java.util.ArrayList<>();
        java.util.Set<String> ids = java.util.concurrent.ConcurrentHashMap.newKeySet();
        for (String t : tokens) threads.add(new Thread(() -> ids.add(f.service.complete(t, RegistrationFixture.localForm(), false).profile().id())));
        threads.forEach(Thread::start);
        for (Thread t : threads) t.join();
        assertEquals(n, ids.size(), "20 different ids");
        assertEquals(14 + n, f.uc2.users.findAll().size(), "all profiles stored");
        assertTrue(ids.contains("L08") && ids.contains("L27"), "ids continue the local series: " + ids);
    }
}
