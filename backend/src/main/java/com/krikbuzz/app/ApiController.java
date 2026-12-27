package com.krikbuzz.app;

import com.krikbuzz.core.Ball;
import com.krikbuzz.core.RateLimiter;
import com.krikbuzz.core.Stats;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ApiController {
    record Credentials(String email, String password, String name) {}
    record Prediction(Integer innings, Integer over, String bucket) {}
    record ChatText(String text) {}
    record Question(String question) {}
    record Simulate(Integer count) {}

    private static final String AUTH = "Authorization";

    private final Auth auth;
    private final Matches matches;
    private final Store store;
    private final Ai ai;
    private final Hub hub;
    private final Bus bus;
    private final RateLimiter chatLimit = new RateLimiter(5, 10_000);
    private final RateLimiter askLimit = new RateLimiter(5, 30_000);

    public ApiController(Auth auth, Matches matches, Store store, Ai ai, Hub hub, Bus bus) {
        this.auth = auth;
        this.matches = matches;
        this.store = store;
        this.ai = ai;
        this.hub = hub;
        this.bus = bus;
    }

    @GetMapping("/health")
    Map<String, String> health() { return Map.of("status", "ok"); }

    @PostMapping("/auth/signup")
    Map<String, Object> signup(@RequestBody Credentials c) { return auth.signup(c.email(), c.password(), c.name()); }

    @PostMapping("/auth/login")
    Map<String, Object> login(@RequestBody Credentials c) { return auth.login(c.email(), c.password()); }

    @GetMapping("/matches")
    Map<String, Object> list() {
        return Map.of("matches", List.of(matches.view("demo"), matches.view("practice")));
    }

    @GetMapping("/matches/{id}")
    Map<String, Object> one(@PathVariable("id") String id) { return matches.view(id); }

    @GetMapping("/matches/{id}/balls")
    Map<String, Object> balls(@PathVariable("id") String id,
                              @RequestParam(name = "since", defaultValue = "0") long since) {
        matches.check(id);
        return Map.of("balls", store.ballsSince(id, since).stream().map(Ball::toJson).toList());
    }

    @GetMapping("/matches/{id}/scorecard")
    Map<String, Object> scorecard(@PathVariable("id") String id) {
        matches.check(id);
        Ball last = store.lastBall(id);
        if (last == null) return Map.of("innings", List.of(), "summaries", List.of());
        List<Ball> game = store.gameBalls(id, last.game());
        var innings = game.stream().map(Ball::innings).distinct().map(n -> {
            List<Ball> balls = game.stream().filter(b -> b.innings() == n).toList();
            return Map.of("innings", n, "team", balls.get(0).battingTeam(),
                    "batting", Stats.batting(balls), "bowling", Stats.bowling(balls));
        }).toList();
        return Map.of("innings", innings, "summaries", store.summaries(id, last.game()));
    }

    @PostMapping("/matches/{id}/predictions")
    Map<String, Object> predict(@PathVariable("id") String id,
                                @RequestHeader(name = AUTH, required = false) String header,
                                @RequestBody Prediction p) {
        return matches.predict(id, auth.require(header).id(), p.innings(), p.over(), p.bucket());
    }

    @GetMapping("/matches/{id}/leaderboard")
    Map<String, Object> leaderboard(@PathVariable("id") String id) {
        matches.check(id);
        return Map.of("leaderboard", store.leaderboard(id));
    }

    @GetMapping("/matches/{id}/chat")
    Map<String, Object> chatHistory(@PathVariable("id") String id) {
        matches.check(id);
        return Map.of("messages", store.recentChat(id));
    }

    @PostMapping("/matches/{id}/chat")
    Map<String, Object> chat(@PathVariable("id") String id,
                             @RequestHeader(name = AUTH, required = false) String header,
                             @RequestBody ChatText body) {
        Store.User user = auth.require(header);
        matches.check(id);
        String text = body.text() == null ? "" : body.text().trim();
        if (text.isEmpty() || text.length() > 300) throw new ApiException(400, "Message must be 1 to 300 characters");
        long now = System.currentTimeMillis();
        if (!chatLimit.allow(String.valueOf(user.id()), now)) {
            throw new ApiException(429, "Slow down: 5 messages per 10 seconds");
        }
        if (ai.isAbusive(text)) throw new ApiException(422, "Message blocked by moderation");
        store.addChat(id, user.id(), user.name(), text, now);
        Map<String, Object> message = Map.of("type", "chat", "name", user.name(), "text", text, "at", now);
        bus.publish(id, hub.json(message));
        return message;
    }

    @PostMapping("/matches/{id}/ask")
    Map<String, String> ask(@PathVariable("id") String id,
                            @RequestHeader(name = AUTH, required = false) String header,
                            @RequestBody Question body) {
        Store.User user = auth.require(header);
        matches.check(id);
        String question = body.question() == null ? "" : body.question().trim();
        if (question.isEmpty() || question.length() > 200) {
            throw new ApiException(400, "Question must be 1 to 200 characters");
        }
        if (!askLimit.allow(String.valueOf(user.id()), System.currentTimeMillis())) {
            throw new ApiException(429, "Too many questions, try again shortly");
        }
        Ball last = store.lastBall(id);
        return Map.of("answer", ai.ask(question, last == null ? List.of() : store.gameBalls(id, last.game())));
    }

    @PostMapping("/matches/{id}/simulate")
    Map<String, Object> simulate(@PathVariable("id") String id,
                                 @RequestHeader(name = AUTH, required = false) String header,
                                 @RequestBody(required = false) Simulate body) {
        auth.requireAdmin(header);
        matches.check(id);
        int count = body == null || body.count() == null ? 1 : Math.max(1, Math.min(body.count(), 36));
        return Map.of("balls", java.util.stream.IntStream.range(0, count)
                .mapToObj(i -> matches.bowl(id).toJson()).toList());
    }
}
