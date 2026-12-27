package com.krikbuzz.core;

import java.util.List;

public final class CricketRules {
    public static final int OVERS = 20;
    public static final List<String> BUCKETS = List.of("0-5", "6-10", "11+");

    private CricketRules() {}

    public static String overs(int legalBalls) { return legalBalls / 6 + "." + legalBalls % 6; }

    public static double runRate(int score, int legalBalls) {
        return legalBalls == 0 ? 0 : Math.round(score * 600.0 / legalBalls) / 100.0;
    }

    public static boolean inningsOver(Ball b) {
        return b.wickets() >= 10 || b.legalBalls() >= OVERS * 6 || (b.innings() == 2 && b.score() >= b.target());
    }

    /** True if this ball finishes its over (6th legal ball, or the innings ends). */
    public static boolean overComplete(Ball b) {
        return (b.legal() && b.legalBalls() % 6 == 0) || inningsOver(b);
    }

    public static String bucketFor(int runs) { return runs <= 5 ? "0-5" : runs <= 10 ? "6-10" : "11+"; }

    /** 10 for the right bucket, 3 for a neighbouring one, otherwise 0. */
    public static int points(String predicted, int runs) {
        int gap = Math.abs(BUCKETS.indexOf(predicted) - BUCKETS.indexOf(bucketFor(runs)));
        return gap == 0 ? 10 : gap == 1 ? 3 : 0;
    }

    public record OverRef(int game, int innings, int over) {}

    /** The only over open for predictions: the next one with no delivery bowled yet. */
    public static OverRef nextOpenOver(Ball last) {
        if (last == null) return new OverRef(1, 1, 1);
        OverRef afterInnings = last.innings() == 1
                ? new OverRef(last.game(), 2, 1)
                : new OverRef(last.game() + 1, 1, 1);
        if (inningsOver(last)) return afterInnings;
        int current = last.legalBalls() / 6 + 1;
        // A wide or no-ball starts the over even though no legal ball has been counted.
        int next = last.over() == current ? current + 1 : current;
        return next > OVERS ? afterInnings : new OverRef(last.game(), last.innings(), next);
    }
}
