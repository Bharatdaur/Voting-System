package com.voting.system;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.voting.system.entity.Role;
import com.voting.system.entity.UserEntity;
import com.voting.system.repository.UserRepository;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

/**
 * Verifies cross-origin SPA CSRF stability against a real Tomcat HTTP server.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class CsrfCrossOriginHttpTest extends PostgresIntegrationTestSupport {

    @LocalServerPort
    private int port;

    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void authenticatedGetsDoNotRotateXsrfTokenAndAdminPostSucceeds() throws Exception {
        String email = "http-admin-" + UUID.randomUUID().toString().substring(0, 6) + "@acropolis.edu.in";
        UserEntity admin = new UserEntity();
        admin.setFullName("HTTP Admin");
        admin.setEmail(email);
        admin.setPasswordHash(passwordEncoder.encode("Admin@2026!"));
        admin.setRole(Role.ADMIN);
        admin.setActive(true);
        admin.setEmailVerified(true);
        userRepository.save(admin);

        HttpClient client = HttpClient.newHttpClient();
        String baseUrl = "http://localhost:" + port;

        // 1. Fetch CSRF token
        HttpResponse<String> csrfResp = client.send(
            HttpRequest.newBuilder(URI.create(baseUrl + "/api/auth/csrf")).GET().build(),
            HttpResponse.BodyHandlers.ofString()
        );
        assertThat(csrfResp.statusCode()).isEqualTo(200);
        String headerToken = objectMapper.readTree(csrfResp.body()).get("token").asText();
        String xsrfCookie = extractCookiePair(csrfResp.headers().allValues("Set-Cookie"), "XSRF-TOKEN");
        assertThat(xsrfCookie).isNotNull();

        // 2. Login
        HttpResponse<String> loginResp = client.send(
            HttpRequest.newBuilder(URI.create(baseUrl + "/api/auth/login"))
                .header("Content-Type", "application/json")
                .header("Cookie", xsrfCookie)
                .header("X-XSRF-TOKEN", headerToken)
                .POST(HttpRequest.BodyPublishers.ofString(
                    objectMapper.writeValueAsString(Map.of("email", email, "password", "Admin@2026!"))
                ))
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );
        assertThat(loginResp.statusCode()).isEqualTo(200);
        String accessCookie = extractCookiePair(loginResp.headers().allValues("Set-Cookie"), "access_token");
        assertThat(accessCookie).isNotNull();

        String cookieHeader = xsrfCookie + "; " + accessCookie;

        // 3. Authenticated GETs must NOT rotate or clear XSRF-TOKEN
        HttpResponse<String> dashResp = client.send(
            HttpRequest.newBuilder(URI.create(baseUrl + "/api/admin/dashboard"))
                .header("Cookie", cookieHeader)
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );
        assertThat(dashResp.statusCode()).isEqualTo(200);
        assertThat(extractCookiePair(dashResp.headers().allValues("Set-Cookie"), "XSRF-TOKEN")).isNull();

        HttpResponse<String> pollsResp = client.send(
            HttpRequest.newBuilder(URI.create(baseUrl + "/api/admin/polls"))
                .header("Cookie", cookieHeader)
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );
        assertThat(pollsResp.statusCode()).isEqualTo(200);
        assertThat(extractCookiePair(pollsResp.headers().allValues("Set-Cookie"), "XSRF-TOKEN")).isNull();

        // 4. Subsequent POST /api/admin/polls using original CSRF token succeeds (201)
        HttpResponse<String> createResp = client.send(
            HttpRequest.newBuilder(URI.create(baseUrl + "/api/admin/polls"))
                .header("Content-Type", "application/json")
                .header("Cookie", cookieHeader)
                .header("X-XSRF-TOKEN", headerToken)
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(Map.of(
                    "title", "HTTP CSRF Poll",
                    "description", "End-to-end HTTP CSRF check",
                    "category", "Selection Competition",
                    "startTime", Instant.now().plus(1, ChronoUnit.HOURS).toString(),
                    "endTime", Instant.now().plus(2, ChronoUnit.DAYS).toString()
                ))))
                .build(),
            HttpResponse.BodyHandlers.ofString()
        );
        assertThat(createResp.statusCode()).isEqualTo(201);
    }

    private static String extractCookiePair(List<String> setCookieHeaders, String name) {
        for (String header : setCookieHeaders) {
            if (header.startsWith(name + "=")) {
                return header.split(";", 2)[0];
            }
        }
        return null;
    }
}
