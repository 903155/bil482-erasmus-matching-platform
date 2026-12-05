package com.sangreyoro.matching.data;

import com.sangreyoro.matching.domain.Account;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Thread-safe in-memory account store (same approach as the other repositories of the prototype). */
public class InMemoryAccountRepository implements AccountRepository {
    private final Map<String, Account> byId = new ConcurrentHashMap<>();
    private final Map<String, Account> byEmail = new ConcurrentHashMap<>();

    @Override
    public Optional<Account> findByStudentId(String studentId) {
        return Optional.ofNullable(byId.get(studentId));
    }

    @Override
    public Optional<Account> findByEmail(String email) {
        return email == null ? Optional.empty() : Optional.ofNullable(byEmail.get(email.trim().toLowerCase(Locale.ROOT)));
    }

    @Override
    public synchronized void save(Account account) {
        byId.put(account.studentId(), account);
        byEmail.put(account.email().toLowerCase(Locale.ROOT), account);
    }
}
