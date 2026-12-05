package com.sangreyoro.matching.business.registration;

import com.sangreyoro.matching.business.authentication.AuthenticationProvider;
import com.sangreyoro.matching.business.authentication.VerifiedIdentity;
import com.sangreyoro.matching.data.AccountRepository;
import com.sangreyoro.matching.data.InvitationCodeRepository;
import com.sangreyoro.matching.data.UserRepository;
import com.sangreyoro.matching.domain.Account;
import com.sangreyoro.matching.domain.AuthMethod;
import com.sangreyoro.matching.domain.InvitationCode;
import com.sangreyoro.matching.domain.Student;
import com.sangreyoro.matching.domain.StudentType;
import com.sangreyoro.matching.exception.AccountAlreadyExistsException;
import com.sangreyoro.matching.exception.InvalidCredentialsException;
import com.sangreyoro.matching.exception.InvalidInvitationCodeException;
import com.sangreyoro.matching.exception.ProfileValidationException;
import com.sangreyoro.matching.exception.RegistrationExpiredException;
import com.sangreyoro.matching.exception.StudentNotFoundException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * Business Layer service of UC1 "Register &amp; Create Profile" (SRS 3.2).
 * <p>
 * Registration has two steps, like the screens of the use case:
 * <ol>
 *   <li>identity: {@link #startWithEduroam} (UC1-S2…S4) or {@link #startWithInvitation} (UC1-A1) returns a
 *       token valid for 15 minutes;</li>
 *   <li>profile: {@link #complete} (UC1-S5…S10) creates the user with the Factory Method and stores it.</li>
 * </ol>
 * ADAPTER pattern – role: <b>Client</b>. eduroam is reached only through {@link AuthenticationProvider}.
 * <br>FACTORY METHOD pattern – role: <b>Client</b>. Users are built by the {@link StudentCreator} of the
 * selected type; this class contains no if/else on the student type.
 * <p>
 * Dependencies are injected through the constructor, so tests use other repositories, a fixed clock and the
 * mock eduroam service without changing this class.
 */
public class UserService {
    private static final Logger LOG = Logger.getLogger(UserService.class.getName());
    static final Duration TOKEN_TTL = Duration.ofMinutes(15);
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final int MIN_PASSWORD = 8;

    private record Pending(VerifiedIdentity identity, String invitationCode, Instant expiresAt) {
    }

    private final UserRepository users;
    private final AccountRepository accounts;
    private final InvitationCodeRepository invitations;
    private final AuthenticationProvider authentication;
    private final StudentCreators creators;
    private final Clock clock;
    private final Map<String, Pending> pending = new ConcurrentHashMap<>();
    private final Map<String, Integer> failedAttempts = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();

    public UserService(UserRepository users, AccountRepository accounts, InvitationCodeRepository invitations,
                       AuthenticationProvider authentication, StudentCreators creators, Clock clock) {
        this.users = users;
        this.accounts = accounts;
        this.invitations = invitations;
        this.authentication = authentication;
        this.creators = creators;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ step 1: identity

    /** UC1-S2…S4: verifies the eduroam credentials through the Adapter. */
    public RegistrationStart startWithEduroam(String username, String password) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (RegistrationForm.text(username).isEmpty()) errors.put("username", "Enter your eduroam username.");
        if (password == null || password.isEmpty()) errors.put("password", "Enter your eduroam password.");
        if (!errors.isEmpty()) throw new ProfileValidationException(errors);

        String key = username.trim().toLowerCase(Locale.ROOT);
        VerifiedIdentity identity;
        try {
            identity = authentication.authenticate(username, password);
        } catch (InvalidCredentialsException e) {
            int attempts = failedAttempts.merge(key, 1, Integer::sum);   // UC1-E1: count and suggest UC1-A1 at 3
            LOG.info(() -> "UC1-E1 failed eduroam attempt " + attempts + " for " + key);
            throw new InvalidCredentialsException(attempts);
        }
        failedAttempts.remove(key);
        ensureNoAccount(identity.email());
        return remember(identity, null);
    }

    /** UC1-A1: registration with an invitation code, an e-mail address and a password. */
    public RegistrationStart startWithInvitation(String code, String fullName, String email, String password) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (RegistrationForm.text(code).isEmpty()) errors.put("code", "Enter your invitation code.");
        if (RegistrationForm.text(fullName).isEmpty()) errors.put("name", "Enter your full name.");
        if (!EMAIL.matcher(RegistrationForm.text(email)).matches()) errors.put("email", "Enter a valid e-mail address.");
        if (password == null || password.length() < MIN_PASSWORD)
            errors.put("password", "The password must have at least " + MIN_PASSWORD + " characters.");
        if (!errors.isEmpty()) throw new ProfileValidationException(errors);

        InvitationCode invitation = checkCode(code);
        String mail = email.trim().toLowerCase(Locale.ROOT);
        ensureNoAccount(mail);
        return remember(new VerifiedIdentity(fullName.trim(), mail, "", AuthMethod.INVITATION_CODE, hash(password)),
                invitation.code());
    }

    // ------------------------------------------------------------------ step 2: profile

    /**
     * UC1-S5…S9: creates the user of the selected type with its Factory Method and stores profile and
     * account together. With {@code draft} the profile may be incomplete (UC1-A2): the account exists but the
     * student is not matched until the profile is completed with {@link #updateProfile}.
     */
    public NewUser complete(String token, RegistrationForm form, boolean draft) {
        Pending p = pending.get(token == null ? "" : token);
        if (p == null || !clock.instant().isBefore(p.expiresAt())) {
            if (p != null) pending.remove(token);
            throw new RegistrationExpiredException();
        }
        StudentType type = StudentCreators.parseType(form.type());
        if (type == null) throw new ProfileValidationException(Map.of("type", "Choose Erasmus or local student."));
        StudentCreator creator = creators.forType(type);

        // One lock for check + id + save, so two parallel registrations cannot get the same id or e-mail.
        synchronized (this) {
            ensureNoAccount(p.identity().email());
            if (p.invitationCode() != null) checkCode(p.invitationCode());   // still unused and valid
            NewUser user = creator.create(nextId(creator.idPrefix()), p.identity(), form, draft, clock.instant());
            users.save(user.profile());
            accounts.save(user.account());
            if (p.invitationCode() != null) {
                invitations.find(p.invitationCode()).ifPresent(c -> invitations.save(c.markUsed()));
            }
            pending.remove(token);
            LOG.info(() -> "UC1-S9 registered " + user.profile() + " via " + user.account().authMethod()
                    + (user.profile().isProfileComplete() ? "" : " (draft, UC1-A2)"));
            return user;
        }
    }

    /** FR-1.5 and UC1-A2: edits a profile; the student type and the account do not change. */
    public Student updateProfile(String studentId, RegistrationForm form, boolean draft) {
        Student current = users.findById(studentId).orElseThrow(() -> new StudentNotFoundException(studentId));
        Student updated = creators.forType(current.type()).update(current, current.name(), form, draft);
        users.save(updated);
        LOG.info(() -> "FR-1.5 profile of " + updated + " updated" + (updated.isProfileComplete() ? "" : " (still a draft)"));
        return updated;
    }

    public Optional<Account> account(String studentId) {
        return accounts.findByStudentId(studentId);
    }

    // ------------------------------------------------------------------ helpers

    private RegistrationStart remember(VerifiedIdentity identity, String invitationCode) {
        Instant now = clock.instant();
        pending.values().removeIf(p -> !now.isBefore(p.expiresAt()));   // forget old sessions
        String token = UUID.randomUUID().toString();
        Instant expires = now.plus(TOKEN_TTL);
        pending.put(token, new Pending(identity, invitationCode, expires));
        return new RegistrationStart(token, identity.fullName(), identity.email(), identity.institution(),
                identity.method(), expires);
    }

    /** UC1-E3: an e-mail can be registered only once. */
    private void ensureNoAccount(String email) {
        accounts.findByEmail(email).ifPresent(a -> {
            throw new AccountAlreadyExistsException(email, a.studentId());
        });
    }

    /** UC1-E4: the code must exist, be unused and not expired. */
    private InvitationCode checkCode(String code) {
        InvitationCode c = invitations.find(code).orElseThrow(
                () -> new InvalidInvitationCodeException(code.trim(), InvalidInvitationCodeException.Reason.UNKNOWN));
        if (c.used()) throw new InvalidInvitationCodeException(c.code(), InvalidInvitationCodeException.Reason.USED);
        if (c.isExpired(clock.instant()))
            throw new InvalidInvitationCodeException(c.code(), InvalidInvitationCodeException.Reason.EXPIRED);
        return c;
    }

    /** Next free id of a series, e.g. E08 after E01…E07. */
    private String nextId(String prefix) {
        int max = 0;
        for (Student s : users.findAll()) {
            String id = s.id();
            if (id.startsWith(prefix) && id.length() > prefix.length() && id.substring(prefix.length()).chars().allMatch(Character::isDigit)) {
                max = Math.max(max, Integer.parseInt(id.substring(prefix.length())));
            }
        }
        return String.format("%s%02d", prefix, max + 1);
    }

    /** Salted SHA-256 ("salt:hash", Base64). Passwords are never stored in clear text (NFR security). */
    private String hash(String password) {
        byte[] salt = new byte[16];
        random.nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt) + ":" + Base64.getEncoder().encodeToString(digest(salt, password));
    }

    /** Checks a password against a stored hash (used by tests and, later, by the login). */
    public static boolean passwordMatches(String password, String stored) {
        if (stored == null || !stored.contains(":")) return false;
        String[] p = stored.split(":");
        byte[] expected = Base64.getDecoder().decode(p[1]);
        return MessageDigest.isEqual(expected, digest(Base64.getDecoder().decode(p[0]), password));
    }

    private static byte[] digest(byte[] salt, String password) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(salt);
            return md.digest(password.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is always available in the JDK", e);
        }
    }
}
