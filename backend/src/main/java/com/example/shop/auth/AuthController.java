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

    private final AccountService accounts;
    private final boolean google;

    public AuthController(AccountService accounts, ObjectProvider<ClientRegistrationRepository> registrations) {
        this.accounts = accounts;
        this.google = registrations.getIfAvailable() != null;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    void register(@Valid @RequestBody RegisterRequest r) {
        accounts.register(r.name(), r.email(), r.password());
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
