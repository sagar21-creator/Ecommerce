package com.example.shop.auth;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
public class AppUser {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    private String email;
    private String passwordHash;
    private String googleSub;
    private String role = "CUSTOMER";
    private boolean emailVerified;
    private Instant termsAcceptedAt;

    protected AppUser() {}

    public static AppUser withPassword(String name, String email, String passwordHash) {
        var u = new AppUser();
        u.name = name;
        u.email = email;
        u.passwordHash = passwordHash;
        u.termsAcceptedAt = Instant.now();
        return u;
    }

    public static AppUser fromGoogle(String name, String email, String sub) {
        var u = new AppUser();
        u.name = name;
        u.email = email;
        u.googleSub = sub;
        u.emailVerified = true;
        u.termsAcceptedAt = Instant.now();
        return u;
    }

    /** Google has proved who owns this email. A password set by an unverified signup is removed. */
    public boolean linkGoogle(String sub) {
        boolean wasUnverified = !emailVerified;
        if (wasUnverified) passwordHash = null;
        googleSub = sub;
        emailVerified = true;
        return wasUnverified;
    }

    public void changePassword(String hash) { this.passwordHash = hash; this.emailVerified = true; }
    public void markVerified() { this.emailVerified = true; }

    public Long getId() { return id; }
    public boolean isEmailVerified() { return emailVerified; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getRole() { return role; }
}
