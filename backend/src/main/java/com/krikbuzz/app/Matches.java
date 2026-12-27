package com.krikbuzz.app;

import com.krikbuzz.core.Ball;
import com.krikbuzz.core.BallGenerator;
import com.krikbuzz.core.CricketRules;
import com.krikbuzz.core.Teams;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class Matches {
    /** demo is bowled automatically; practice moves only when an admin calls /simulate. */
    public static final Map<String, String> ALL = Map.of(
            "demo", Teams.HOME + " vs " + Teams.AWAY, "practice", "Practice match (admin controlled)");

    private final Store store;
    private final Hub hub;
    private final Bus bus;
    private final Ai ai;
    private final boolean simulate;
    private final Random random = new Random();
    private final Map<String, Object> locks = new ConcurrentHashMap<>();

    public Matches(Store store, Hub hub, Bus bus, Ai ai, @Value("${app.simulator.enabled}") boolean simulate) {
        this.store = store;
        this.hub = hub;
        this.bus = bus;
        this.ai = ai;
        this.simulate = simulate;
    }

    public void check(String matchId) {
        if (!ALL.containsKey(matchId)) throw new ApiException(404, "No such match");
    }

    /** Run exactly one instance with SIMULATOR_ENABLED=true. */
    @Scheduled(fixedRateString = "${app.simulator.interval-ms}")
    public void tick() {
        if (simulate) bowl("demo");
    }

    public Ball bowl(String matchId) {
        // One lock per match: a ball and a prediction can never interleave.
        synchronized (lock(matchId)) {
            Ball prev = store.lastBall(matchId);
            Ball ball = BallGenerator.next(matchId, prev, random);
            store.saveBall(ball); // stored before anyone sees it, so replay is always complete
            bus.publish(matchId, hub.json(ball.toJson()));
            if (CricketRules.overComplete(ball)) scoreOver(ball);
            if (CricketRules.inningsOver(ball)) ai.summarise(matchId, ball.game(), ball.innings());
            if (prev != null && prev.game() != ball.game()) store.prune(matchId, ball.game());
            ai.commentate(ball);
            return ball;
        }
    }

    private void scoreOver(Ball last) {
        int runs = store.gameBalls(last.matchId(), last.game()).stream()
                .filter(b -> b.innings() == last.innings() && b.over() == last.over())
                .mapToInt(Ball::runs).sum();
        for (String bucket : CricketRules.BUCKETS) {
            store.scoreOver(last.matchId(), last.game(), last.innings(), last.over(), bucket,
                    CricketRules.points(bucket, runs));
        }
        bus.publish(last.matchId(), hub.json(Map.of("type", "leaderboard", "innings", last.innings(),
                "over", last.over(), "runs", runs, "leaderboard", store.leaderboard(last.matchId()))));
    }

    public Map<String, Object> predict(String matchId, long userId, Integer innings, Integer over, String bucket) {
        check(matchId);
        if (innings == null || over == null || bucket == null || !CricketRules.BUCKETS.contains(bucket)) {
            throw new ApiException(400, "Send innings, over and bucket (0-5, 6-10 or 11+)");
        }
        synchronized (lock(matchId)) {
            CricketRules.OverRef open = CricketRules.nextOpenOver(store.lastBall(matchId));
            if (innings != open.innings() || over != open.over()) {
                throw new ApiException(409, "Locked. Predictions are open for innings " + open.innings()
                        + ", over " + open.over());
            }
            try {
                store.addPrediction(matchId, open.game(), innings, over, userId, bucket);
            } catch (DuplicateKeyException e) {
                throw new ApiException(409, "You already predicted this over");
            }
        }
        return Map.of("innings", innings, "over", over, "bucket", bucket);
    }

    public Map<String, Object> view(String matchId) {
        check(matchId);
        Ball last = store.lastBall(matchId);
        CricketRules.OverRef open = CricketRules.nextOpenOver(last);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", matchId);
        m.put("title", ALL.get(matchId));
        m.put("status", last == null ? "upcoming" : "live");
        m.put("latestSeq", last == null ? 0 : last.seq());
        m.put("latest", last == null ? null : last.toJson());
        m.put("nextOver", Map.of("innings", open.innings(), "over", open.over()));
        return m;
    }

    private Object lock(String matchId) { return locks.computeIfAbsent(matchId, k -> new Object()); }
}
