package com.sangreyoro.matching.domain;

/** A moderator or administrator of the platform (UC4-S5, UC4-S6). */
public record Staff(String id, String name, StaffRole role) {
}
