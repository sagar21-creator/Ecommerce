package com.example.shop.common;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

/** R-19 */
class ProfileGuardTest {
    private MockEnvironment env(String url, String... profiles) {
        var e = new MockEnvironment().withProperty("app.url", url);
        e.setActiveProfiles(profiles);
        return e;
    }

    @Test
    void publicAddressWithoutProdIsRefused() {
        assertNotNull(ProfileGuard.problem(env("https://shop.example.com")));
        assertNotNull(ProfileGuard.problem(env("https://shop.example.com", "google")));
    }

    @Test
    void safeSetupsAreAllowed() {
        assertNull(ProfileGuard.problem(env("https://shop.example.com", "prod")));
        assertNull(ProfileGuard.problem(env("https://shop.example.com", "prod", "google")));
        assertNull(ProfileGuard.problem(env("https://my-space-3000.app.github.dev")));   // Codespaces development
        assertNull(ProfileGuard.problem(env("http://localhost:3000")));
        assertNull(ProfileGuard.problem(env("http://localhost:3000", "google")));
    }
}
