package com.example.shop.auth;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.session.data.redis.config.annotation.web.http.EnableRedisIndexedHttpSession;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.DefaultCookieSerializer;

@Configuration
@EnableRedisIndexedHttpSession(maxInactiveIntervalInSeconds = 7 * 24 * 60 * 60)
public class SecurityConfig {

    @Bean
    SecurityFilterChain security(HttpSecurity http, org.springframework.data.redis.core.StringRedisTemplate redis, AccountService accounts, LoginAttempts attempts,
                                 FindByIndexNameSessionRepository<? extends Session> sessions,
                                 ObjectProvider<ClientRegistrationRepository> registrations,
                                 @Value("${app.url}") String appUrl,
                                 @Value("${server.servlet.session.cookie.secure:false}") boolean secureCookie) throws Exception {
        // The CSRF cookie must be readable by the page's script (that is how the token is sent back), so it is not HttpOnly.
        var csrfRepo = CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrfRepo.setCookieCustomizer(c -> c.sameSite("Lax").secure(secureCookie));
        http
            // not a bean on purpose: as a bean it would also be registered a second time in the servlet container
            .addFilterBefore(new RateLimitFilter(redis), org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter.class)
            .authorizeHttpRequests(a -> a
                .requestMatchers("/api/auth/me").authenticated()
                // staff handle orders and returns; money, catalogue and people are for the owner
                .requestMatchers("/api/admin/orders/**", "/api/admin/orders", "/api/admin/returns/**", "/api/admin/returns").hasAnyRole("OWNER", "STAFF")
                .requestMatchers("/api/admin/**").hasRole("OWNER")
                .requestMatchers("/api/auth/**", "/api/cart/**", "/api/checkout/**", "/api/orders/**", "/api/hooks/**", "/actuator/health", "/error").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/categories", "/api/collections", "/api/brands", "/api/products", "/api/products/*", "/api/products/*/reviews", "/api/products/*/together", "/api/redirect", "/api/banners", "/api/shop", "/api/shelves").permitAll()
                .requestMatchers(HttpMethod.GET, "/uploads/**").permitAll()
                .anyRequest().authenticated())
            .csrf(csrf -> {
                csrf.spa();
                csrf.ignoringRequestMatchers("/api/hooks/**");   // called by a server with a secret header, not by a browser
                csrf.csrfTokenRepository(csrfRepo);
            })
            .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .userDetailsService(accounts)
            .formLogin(f -> f
                .loginPage("/account")
                .loginProcessingUrl("/api/auth/login")
                .usernameParameter("email")
                .successHandler((req, res, auth) -> {
                    attempts.succeeded(auth.getName());
                    res.setStatus(204);
                })
                .failureHandler((req, res, ex) -> {
                    var email = req.getParameter("email");
                    if (email != null) attempts.failed(email);
                    res.setStatus(401);
                })
                .permitAll())
            .logout(l -> l
                .logoutUrl("/api/auth/logout")
                .logoutSuccessHandler((req, res, auth) -> res.setStatus(204)));

        if (registrations.getIfAvailable() != null) {
            http.oauth2Login(o -> o
                .loginPage("/account")
                .successHandler((req, res, auth) -> {
                    var user = (OidcUser) auth.getPrincipal();
                    if (!Boolean.TRUE.equals(user.getEmailVerified())) {
                        req.getSession().invalidate();
                        res.sendRedirect(appUrl + "/account?error=google");
                        return;
                    }
                    if (accounts.googleSignIn(user.getFullName(), user.getEmail(), user.getSubject())) {
                        // end any session opened by whoever registered this email without proving it
                        var current = req.getSession().getId();
                        sessions.findByPrincipalName(auth.getName()).keySet().stream()
                                .filter(id -> !id.equals(current))
                                .forEach(sessions::deleteById);
                    }
                    res.sendRedirect(appUrl + "/account");
                })
                .failureHandler((req, res, ex) -> res.sendRedirect(appUrl + "/account?error=google")));
        }
        return http.build();
    }

    /** Login cookie: HttpOnly (scripts cannot read it), SameSite=Lax, and in production Secure with the __Host- prefix. */
    @Bean
    CookieSerializer cookieSerializer(@Value("${server.servlet.session.cookie.secure:false}") boolean secure) {
        var s = new DefaultCookieSerializer();
        s.setCookieName(secure ? "__Host-session" : "SESSION");
        s.setUseHttpOnlyCookie(true);
        s.setUseSecureCookie(secure);
        s.setSameSite("Lax");
        s.setCookiePath("/");
        return s;
    }
}
