package com.krikbuzz.app;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Any OpenAI-compatible chat API (Groq, Gemini, OpenRouter). Returns null on any failure. */
@Component
public class Llm {
    private static final Logger log = LoggerFactory.getLogger(Llm.class);

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final ObjectMapper mapper;
    private final String key;
    private final String baseUrl;
    private final String model;
    private final String effort;
    private volatile long pausedUntil;

    public Llm(ObjectMapper mapper, @Value("${app.llm.api-key}") String key,
               @Value("${app.llm.base-url}") String baseUrl, @Value("${app.llm.model}") String model,
               @Value("${app.llm.reasoning-effort}") String effort) {
        this.mapper = mapper;
        this.key = key;
        this.baseUrl = baseUrl;
        this.model = model;
        this.effort = effort;
    }

    public boolean available() { return !key.isBlank() && System.currentTimeMillis() >= pausedUntil; }

    public String complete(String system, String user) {
        if (!available()) return null;
        try {
            Map<String, Object> body = new HashMap<>();
            body.put("model", model);
            body.put("temperature", 0.6);
            body.put("max_tokens", 600);
            if (!effort.isBlank()) body.put("reasoning_effort", effort);
            body.put("messages", List.of(Map.of("role", "system", "content", system),
                    Map.of("role", "user", "content", user)));
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/chat/completions"))
                    .timeout(Duration.ofSeconds(5))
                    .header("Authorization", "Bearer " + key)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                if (response.statusCode() == 429) pausedUntil = System.currentTimeMillis() + 60_000;
                log.warn("LLM returned HTTP {}", response.statusCode());
                return null;
            }
            String text = mapper.readTree(response.body()).path("choices").path(0).path("message")
                    .path("content").asText("").trim();
            return text.isEmpty() ? null : text;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (Exception e) {
            log.warn("LLM call failed: {}", e.toString());
            return null;
        }
    }
}
