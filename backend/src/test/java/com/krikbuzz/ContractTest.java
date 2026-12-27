package com.krikbuzz;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "app.simulator.enabled=false", "app.admin-email=admin@test.dev", "app.admin-password=admin-pass-1",
        "app.llm.api-key="})
class ContractTest {
    @Autowired
    TestRestTemplate rest;

    @SuppressWarnings("rawtypes")
    private org.springframework.http.ResponseEntity<Map> post(String path, Object body, String token) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) headers.setBearerAuth(token);
        return rest.exchange(path, HttpMethod.POST, new HttpEntity<>(body, headers), Map.class);
    }

    @Test
    void contract() {
        assertEquals("ok", rest.getForObject("/api/health", Map.class).get("status"));
        var signup = post("/api/auth/signup",
                Map.of("email", "fan@test.dev", "password", "secret1", "name", "Fan"), null);
        assertEquals(200, signup.getStatusCode().value());
        String fan = (String) signup.getBody().get("token");
        String admin = (String) post("/api/auth/login",
                Map.of("email", "admin@test.dev", "password", "admin-pass-1"), null).getBody().get("token");

        String base = "/api/matches/practice";
        var prediction = Map.of("innings", 1, "over", 1, "bucket", "6-10");
        assertEquals(401, post(base + "/predictions", prediction, null).getStatusCode().value());
        assertEquals(200, post(base + "/predictions", prediction, fan).getStatusCode().value());
        assertEquals(409, post(base + "/predictions", prediction, fan).getStatusCode().value());

        assertEquals(403, post(base + "/simulate", Map.of("count", 1), fan).getStatusCode().value());
        assertEquals(200, post(base + "/simulate", Map.of("count", 8), admin).getStatusCode().value());
        assertEquals(409, post(base + "/predictions", prediction, fan).getStatusCode().value());
        List<?> balls = (List<?>) rest.getForObject(base + "/balls?since=3", Map.class).get("balls");
        assertEquals(5, balls.size());

        assertEquals(422, post(base + "/chat", Map.of("text", "you idiot"), fan).getStatusCode().value());
        for (int i = 0; i < 4; i++) {
            assertEquals(200, post(base + "/chat", Map.of("text", "great over " + i), fan).getStatusCode().value());
        }
        assertEquals(429, post(base + "/chat", Map.of("text", "one more"), fan).getStatusCode().value());
        assertNotNull(post(base + "/ask", Map.of("question", "who is the top scorer?"), fan).getBody().get("answer"));
    }
}
