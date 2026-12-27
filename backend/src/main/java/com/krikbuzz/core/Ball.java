package com.krikbuzz.core;

import java.util.LinkedHashMap;
import java.util.Map;

/** One delivery plus the scoreboard as it stood right after it. */
public record Ball(
        String matchId, long seq, int game, int innings, int over, int ball,
        String battingTeam, String batter, String bowler,
        int batRuns, int extraRuns, String extraType, boolean wicket,
        int score, int wickets, int legalBalls, int target,
        int strikerIdx, int nonStrikerIdx, String commentary) {

    public int runs() { return batRuns + extraRuns; }

    public boolean legal() { return extraType == null; }

    public Ball withCommentary(String text) {
        return new Ball(matchId, seq, game, innings, over, ball, battingTeam, batter, bowler, batRuns, extraRuns,
                extraType, wicket, score, wickets, legalBalls, target, strikerIdx, nonStrikerIdx, text);
    }

    public Map<String, Object> toJson() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", "ball");
        m.put("seq", seq);
        m.put("matchId", matchId);
        m.put("game", game);
        m.put("innings", innings);
        m.put("over", over);
        m.put("ball", ball);
        m.put("battingTeam", battingTeam);
        m.put("batter", batter);
        m.put("bowler", bowler);
        m.put("runs", runs());
        m.put("batRuns", batRuns);
        m.put("extraRuns", extraRuns);
        m.put("extraType", extraType);
        m.put("wicket", wicket);
        m.put("score", score);
        m.put("wickets", wickets);
        m.put("overs", CricketRules.overs(legalBalls));
        m.put("runRate", CricketRules.runRate(score, legalBalls));
        m.put("target", target);
        m.put("inningsOver", CricketRules.inningsOver(this));
        m.put("commentary", commentary);
        return m;
    }
}
