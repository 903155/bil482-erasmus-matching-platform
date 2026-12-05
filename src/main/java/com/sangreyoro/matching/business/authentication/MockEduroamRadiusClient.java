package com.sangreyoro.matching.business.authentication;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * ADAPTER pattern – role: Adaptee. Simulates the eduroam federation (the real service is out of scope,
 * SRS 1.2). Its interface is deliberately different from ours: the user must be written as "user@realm",
 * the password is a char array, and the answer is a RADIUS reply code with attributes instead of an
 * identity object or exceptions.
 * <p>
 * Demo accounts (password in brackets):
 * lucia.martin@unizar.es (erasmus2026), tom.becker@tum.de (erasmus2026),
 * deniz.aydin@etu.edu.tr (tobb2026), selin.koc@etu.edu.tr (tobb2026).
 * It can be switched off to test UC1-E2.
 */
public class MockEduroamRadiusClient {
    private record Entry(char[] password, Map<String, String> attributes) {
    }

    private final Map<String, Entry> directory = new HashMap<>();
    private volatile boolean online = true;
    private final AtomicInteger calls = new AtomicInteger();

    public MockEduroamRadiusClient() {
        add("lucia.martin@unizar.es", "erasmus2026", "Lucía Martín", "Universidad de Zaragoza");
        add("tom.becker@tum.de", "erasmus2026", "Tom Becker", "Technische Universität München");
        add("deniz.aydin@etu.edu.tr", "tobb2026", "Deniz Aydın", "TOBB ETÜ");
        add("selin.koc@etu.edu.tr", "tobb2026", "Selin Koç", "TOBB ETÜ");
    }

    private void add(String user, String password, String displayName, String organization) {
        directory.put(user, new Entry(password.toCharArray(), Map.of(
                "eduPersonPrincipalName", user, "displayName", displayName, "mail", user,
                "schacHomeOrganization", organization)));
    }

    /** Third-party signature: realm-qualified user name and a char[] secret; never throws. */
    public RadiusReply sendAccessRequest(String userAtRealm, char[] secret) {
        calls.incrementAndGet();
        if (!online) return new RadiusReply(RadiusReply.Code.TIMEOUT, Map.of());
        if (userAtRealm == null || !userAtRealm.contains("@")) return new RadiusReply(RadiusReply.Code.ACCESS_REJECT, Map.of());
        Entry e = directory.get(userAtRealm);
        if (e == null || !Arrays.equals(e.password(), secret)) return new RadiusReply(RadiusReply.Code.ACCESS_REJECT, Map.of());
        return new RadiusReply(RadiusReply.Code.ACCESS_ACCEPT, e.attributes());
    }

    /** Adds an account at run time (used by tests). */
    public void addAccount(String user, String password, String displayName, String organization) {
        add(user, password, displayName, organization);
    }

    public void setOnline(boolean online) {
        this.online = online;
    }

    public int calls() {
        return calls.get();
    }
}
