package com.sangreyoro.matching.business.authentication;

import java.util.Map;

/**
 * Reply format of the external eduroam (RADIUS) service, not of our system: a reply code and a map of
 * attributes with the federation's names (displayName, mail, schacHomeOrganization …).
 */
public record RadiusReply(Code code, Map<String, String> attributes) {
    /** RADIUS reply codes. */
    public enum Code { ACCESS_ACCEPT, ACCESS_REJECT, TIMEOUT }
}
