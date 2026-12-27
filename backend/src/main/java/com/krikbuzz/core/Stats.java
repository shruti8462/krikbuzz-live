package com.krikbuzz.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Stats {
    private Stats() {}

    public record Batter(String name, String team, int runs, int balls, int fours, int sixes, boolean out) {}

    public record Bowler(String name, int legalBalls, int runs, int wickets) {}

    public static List<Batter> batting(List<Ball> balls) {
        Map<String, Batter> map = new LinkedHashMap<>();
        for (Ball b : balls) {
            Batter s = map.getOrDefault(b.batter(), new Batter(b.batter(), b.battingTeam(), 0, 0, 0, 0, false));
            map.put(b.batter(), new Batter(s.name(), s.team(), s.runs() + b.batRuns(),
                    s.balls() + ("wide".equals(b.extraType()) ? 0 : 1),
                    s.fours() + (b.batRuns() == 4 ? 1 : 0), s.sixes() + (b.batRuns() == 6 ? 1 : 0),
                    s.out() || b.wicket()));
        }
        return new ArrayList<>(map.values());
    }

    public static List<Bowler> bowling(List<Ball> balls) {
        Map<String, Bowler> map = new LinkedHashMap<>();
        for (Ball b : balls) {
            Bowler s = map.getOrDefault(b.bowler(), new Bowler(b.bowler(), 0, 0, 0));
            map.put(b.bowler(), new Bowler(s.name(), s.legalBalls() + (b.legal() ? 1 : 0),
                    s.runs() + b.runs(), s.wickets() + (b.wicket() ? 1 : 0)));
        }
        return new ArrayList<>(map.values());
    }

    public static Batter topScorer(List<Ball> balls) {
        return batting(balls).stream().max(Comparator.comparingInt(Batter::runs)).orElse(null);
    }

    public static Bowler bestBowler(List<Ball> balls) {
        return bowling(balls).stream()
                .max(Comparator.comparingInt(Bowler::wickets).thenComparingInt(b -> -b.runs())).orElse(null);
    }

    /** Three highlights of one finished innings, worked out in code so every figure is real. */
    public static List<String> highlights(List<Ball> innings) {
        if (innings.isEmpty()) return List.of();
        Batter top = topScorer(innings);
        Bowler best = bestBowler(innings);
        Map<Integer, Integer> overs = new LinkedHashMap<>();
        innings.forEach(b -> overs.merge(b.over(), b.runs(), Integer::sum));
        var big = overs.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow();
        return List.of(
                "Top score: " + top.name() + ", " + top.runs() + " off " + top.balls() + " balls",
                "Best bowling: " + best.name() + ", " + best.wickets() + " wickets for " + best.runs() + " runs",
                "Biggest over: over " + big.getKey() + " went for " + big.getValue() + " runs");
    }
}
