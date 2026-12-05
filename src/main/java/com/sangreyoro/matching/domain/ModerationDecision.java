package com.sangreyoro.matching.domain;

import java.util.Locale;
import java.util.Set;

/**
 * Decisions of UC4-S5 (moderator) and UC4-S6 (administrator). Each decision says who may take it and which final
 * status it gives to the report.
 */
public enum ModerationDecision {
    DISMISS("No violation found", Set.of(StaffRole.MODERATOR, StaffRole.ADMIN)),
    HIDE_CONTENT("Content hidden", Set.of(StaffRole.MODERATOR, StaffRole.ADMIN)),
    WARN_USER("User warned", Set.of(StaffRole.MODERATOR)),
    ESCALATE("Escalated to an administrator", Set.of(StaffRole.MODERATOR)),
    DELETE_CONTENT("Content deleted", Set.of(StaffRole.ADMIN)),
    SUSPEND_ACCOUNT("Account suspended", Set.of(StaffRole.ADMIN)),
    BAN_ACCOUNT("Account banned", Set.of(StaffRole.ADMIN));

    private final String label;
    private final Set<StaffRole> allowedFor;

    ModerationDecision(String label, Set<StaffRole> allowedFor) {
        this.label = label;
        this.allowedFor = allowedFor;
    }

    public String label() { return label; }

    public boolean allowedFor(StaffRole role) { return allowedFor.contains(role); }

    public static ModerationDecision parse(String s) {
        try {
            return s == null ? null : valueOf(s.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
