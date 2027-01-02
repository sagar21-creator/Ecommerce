package com.example.shop.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.security.Principal;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    public record RegisterRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Email @Size(max = 254) String email,
            @NotNull @Size(min = 8, max = 72) String password,
            @AssertTrue boolean acceptTerms) {}

    public record Me(String name, String email, String role) {}

    public record EmailOnly(@NotBlank @Email @Size(max = 254) String email) {}
    public record VerifyEmail(@NotBlank @Size(max = 100) String token, @NotBlank @Size(max = 200) String password) {}
    public record TokenOnly(@NotBlank @Size(max = 100) String token) {}
    public record NewPassword(@NotBlank @Size(max = 100) String token, @NotNull @Size(min = 8, max = 72) String password) {}

    private final AccountService accounts;
    private final EmailTokenService tokens;
    private final boolean google;

    public AuthController(AccountService accounts, EmailTokenService tokens, ObjectProvider<ClientRegistrationRepository> registrations) {
        this.accounts = accounts;
        this.tokens = tokens;
        this.google = registrations.getIfAvailable() != null;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    void register(@Valid @RequestBody RegisterRequest r) {
        accounts.register(r.name(), r.email(), r.password());
        tokens.sendVerification(r.email().strip().toLowerCase(java.util.Locale.ROOT));
    }

    @PostMapping("/forgot")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void forgot(@Valid @RequestBody EmailOnly r) {
        tokens.sendReset(r.email());
    }

    @PostMapping("/reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reset(@Valid @RequestBody NewPassword r) {
        tokens.reset(r.token(), r.password());
    }

    @PostMapping("/verify")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void verify(@Valid @RequestBody VerifyEmail r) {
        tokens.verify(r.token(), r.password());
    }

    @GetMapping("/me")
    Me me(Principal principal) {
        var u = accounts.byEmail(principal.getName());
        return new Me(u.getName(), u.getEmail(), u.getRole());
    }

    @GetMapping("/providers")
    Map<String, Boolean> providers() {
        return Map.of("google", google);
    }
}
