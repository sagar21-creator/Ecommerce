package com.example.shop.auth;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class AccountService implements UserDetailsService {
    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final LoginAttempts attempts;

    public AccountService(AppUserRepository users, PasswordEncoder encoder, LoginAttempts attempts) {
        this.users = users;
        this.encoder = encoder;
        this.attempts = attempts;
    }

    public void register(String name, String email, String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password is too long");
        }
        var clean = email.strip().toLowerCase(Locale.ROOT);
        if (users.findByEmailIgnoreCase(clean).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists");
        }
        users.save(AppUser.withPassword(name.strip(), clean, encoder.encode(password)));
    }

    /** Returns true if an unverified password account was taken over by its real owner. */
    public boolean googleSignIn(String name, String email, String sub) {
        var clean = email.toLowerCase(Locale.ROOT);
        var existing = users.findByEmailIgnoreCase(clean);
        if (existing.isPresent()) return existing.get().linkGoogle(sub);
        users.save(AppUser.fromGoogle(name, clean, sub));
        return false;
    }

    @Transactional(readOnly = true)
    public AppUser byEmail(String email) {
        return users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) {
        if (attempts.blocked(email)) throw new UsernameNotFoundException("Too many attempts");
        var u = users.findByEmailIgnoreCase(email.strip())
                .filter(x -> x.getPasswordHash() != null)
                .orElseThrow(() -> new UsernameNotFoundException("No password account"));
        return User.withUsername(u.getEmail()).password(u.getPasswordHash()).roles(u.getRole()).build();
    }
}
