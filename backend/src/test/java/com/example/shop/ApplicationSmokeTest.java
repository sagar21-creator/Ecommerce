package com.example.shop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Starts the whole application against a real PostgreSQL and Redis (the CI workflow provides them) and calls it over HTTP.
 * It catches what unit tests cannot: a migration with a SQL mistake, a bean that cannot be built, a broken security rule.
 * It runs only where CI=true, so a plain `mvn test` on a laptop without the databases still passes.
 */
@EnabledIfEnvironmentVariable(named = "CI", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApplicationSmokeTest {
    @Value("${local.server.port}")
    int port;

    private final HttpClient http = HttpClient.newHttpClient();

    private int status(String method, String path) throws Exception {
        var b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        b.method(method, HttpRequest.BodyPublishers.ofString(method.equals("POST") ? "{}" : ""));
        if (method.equals("POST")) b.header("Content-Type", "application/json");
        return http.send(b.build(), HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private String body(String path) throws Exception {
        var r = http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, r.statusCode(), path);
        return r.body();
    }

    @Test
    void healthIsUp() throws Exception {
        assertEquals(200, status("GET", "/actuator/health"));
    }

    @Test
    void publicPagesAnswer() throws Exception {
        assertTrue(body("/api/shop").contains("freeShippingAbove"));
        body("/api/products");
        body("/api/products?q=cleanser");
        body("/api/categories");
        body("/api/brands");
        body("/api/shelves");
    }

    @Test
    void adminAndAccountNeedALogin() throws Exception {
        assertEquals(401, status("GET", "/api/admin/orders"));
        assertEquals(401, status("GET", "/api/admin/payments/queue"));
        assertEquals(401, status("GET", "/api/account/orders"));
    }

    @Test
    void changesWithoutTheCsrfTokenAreRefused() throws Exception {
        assertEquals(403, status("POST", "/api/orders/SH-NOPE/cancel"));
    }

    @Test
    void bankAlertWebhookDoesNotExistWithoutASecret() throws Exception {
        assertEquals(404, status("POST", "/api/hooks/bank-alert"));
    }

    @Test
    void unknownOrderIsNotFound() throws Exception {
        assertEquals(404, status("GET", "/api/orders/SH-NOPE/upi"));
    }
}
