package com.krikbuzz;

import static org.junit.jupiter.api.Assertions.*;

import com.krikbuzz.core.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class CoreTest {
    private static List<Ball> simulate(int count, long seed) {
        Random random = new Random(seed);
        List<Ball> balls = new ArrayList<>();
        Ball prev = null;
        for (int i = 0; i < count; i++) balls.add(prev = BallGenerator.next("t", prev, random));
        return balls;
    }

    @Test
    void scoreboardIsCorrectToTheBall() {
        int score = 0, wickets = 0, legal = 0;
        Ball prev = null;
        for (Ball b : simulate(2000, 7)) {
            if (prev == null || CricketRules.inningsOver(prev)) score = wickets = legal = 0;
            score += b.runs();
            wickets += b.wicket() ? 1 : 0;
            legal += b.legal() ? 1 : 0;
            assertEquals(score, b.score());
            assertEquals(wickets, b.wickets());
            assertEquals(legal, b.legalBalls());
            assertEquals(prev == null ? 1 : prev.seq() + 1, b.seq());
            assertTrue(b.wickets() <= 10 && b.legalBalls() <= 120);
            assertNotEquals(b.strikerIdx(), b.nonStrikerIdx());
            prev = b;
        }
    }

    @Test
    void oversAndRunRate() {
        assertEquals("3.4", CricketRules.overs(22));
        assertEquals(7.5, CricketRules.runRate(30, 24));
        assertEquals(0, CricketRules.runRate(1, 0));
    }

    @Test
    void predictionScoring() {
        assertEquals(10, CricketRules.points("6-10", 8));
        assertEquals(3, CricketRules.points("0-5", 8));
        assertEquals(3, CricketRules.points("11+", 8));
        assertEquals(0, CricketRules.points("0-5", 14));
    }

    @Test
    void onlyAnUnstartedOverIsOpen() {
        assertEquals(new CricketRules.OverRef(1, 1, 1), CricketRules.nextOpenOver(null));
        for (Ball b : simulate(2000, 11)) {
            CricketRules.OverRef open = CricketRules.nextOpenOver(b);
            boolean sameInnings = open.game() == b.game() && open.innings() == b.innings();
            if (sameInnings) assertTrue(open.over() > b.over() || b.legalBalls() == (open.over() - 1) * 6);
        }
    }

    @Test
    void askAnswersFromDataAndRefusesTheRest() {
        List<Ball> game = simulate(60, 3);
        Stats.Batter top = Stats.topScorer(game);
        String q = "Who is the top scorer?";
        assertEquals(AskEngine.Intent.TOP_SCORER, AskEngine.classify(q));
        assertTrue(AskEngine.answer(AskEngine.classify(q), q, game).contains(top.name() + " with " + top.runs()));
        assertEquals(AskEngine.Intent.UNSUPPORTED, AskEngine.classify("Who will win?"));
        assertEquals(AskEngine.Intent.UNSUPPORTED, AskEngine.classify("Top scorer in the last World Cup?"));
        assertNull(AskEngine.classify("How many runs did Dhoni score?"));
        assertEquals(AskEngine.Intent.PLAYER, AskEngine.classify("How many runs has Rao scored?"));
        assertEquals(AskEngine.REFUSAL, AskEngine.answer(null, "What did he eat?", game));
    }

    @Test
    void inventedNumbersAndEventsAreRejected() {
        Ball b = new Ball("t", 1, 1, 1, 1, 1, Teams.HOME, "Arjun Rao", "Om Prakash", 1, 0, null, false,
                1, 0, 1, 0, 1, 0, "");
        assertTrue(Commentary.isGrounded("Arjun Rao nudges Om Prakash away for 1.", b));
        assertFalse(Commentary.isGrounded("Arjun Rao moves to 50!", b));
        assertFalse(Commentary.isGrounded("A huge six from Arjun Rao!", b));
        assertFalse(Commentary.isGrounded("Arjun Rao is out!", b));
    }

    @Test
    void abuseAndRateLimit() {
        assertTrue(AbuseFilter.isAbusive("you are an 1diot"));
        assertFalse(AbuseFilter.isAbusive("What a shot, classic cover drive"));
        RateLimiter limiter = new RateLimiter(5, 10_000);
        for (int i = 0; i < 5; i++) assertTrue(limiter.allow("u", i));
        assertFalse(limiter.allow("u", 6));
        assertTrue(limiter.allow("u", 10_000));
    }

    @Test
    void passwordsAndTokens() {
        String hash = Crypto.hashPassword("secret1");
        assertTrue(Crypto.checkPassword("secret1", hash));
        assertFalse(Crypto.checkPassword("secret2", hash));
        String token = Crypto.sign(42, 1000, "k");
        assertEquals(Long.valueOf(42), Crypto.verify(token, "k", 500));
        assertNull(Crypto.verify(token, "other", 500));
        assertNull(Crypto.verify(token, "k", 2000));
        assertNull(Crypto.verify("43" + token.substring(2), "k", 500));
    }
}
