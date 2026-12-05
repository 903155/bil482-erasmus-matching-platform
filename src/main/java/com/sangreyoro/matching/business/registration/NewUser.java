package com.sangreyoro.matching.business.registration;

import com.sangreyoro.matching.domain.Account;
import com.sangreyoro.matching.domain.Student;

/** Product of the Factory Method (UC1-S6): the matching profile and the account of one new student. */
public record NewUser(Student profile, Account account) {
}
