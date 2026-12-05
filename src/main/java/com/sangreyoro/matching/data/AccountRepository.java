package com.sangreyoro.matching.data;

import com.sangreyoro.matching.domain.Account;

import java.util.Optional;

/** Data Access Layer interface for the accounts created in UC1-S9. */
public interface AccountRepository {
    Optional<Account> findByStudentId(String studentId);

    /** Look-up by e-mail, ignoring case (UC1-E3). */
    Optional<Account> findByEmail(String email);

    void save(Account account);
}
