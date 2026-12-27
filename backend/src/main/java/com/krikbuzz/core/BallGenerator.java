package com.krikbuzz.core;

import java.util.Random;

/** Pure simulator: the next ball depends only on the previous ball, so a restart resumes cleanly. */
public final class BallGenerator {
    private BallGenerator() {}

    public static Ball next(String matchId, Ball prev, Random random) {
        boolean freshInnings = prev == null || CricketRules.inningsOver(prev);
        int game = 1, innings = 1, score = 0, wickets = 0, legal = 0, target = 0, striker = 0, nonStriker = 1;
        String team = Teams.HOME;
        if (prev != null) {
            game = prev.game();
            if (!freshInnings) {
                innings = prev.innings();
                team = prev.battingTeam();
                score = prev.score();
                wickets = prev.wickets();
                legal = prev.legalBalls();
                target = prev.target();
                striker = prev.strikerIdx();
                nonStriker = prev.nonStrikerIdx();
            } else if (prev.innings() == 1) {
                innings = 2;
                team = Teams.other(prev.battingTeam());
                target = prev.score() + 1;
            } else {
                game++;
            }
        }
        int over = legal / 6 + 1;
        int ballNo = legal % 6 + 1;
        String batter = Teams.players(team).get(striker);
        // Five bowlers (the last five names) rotate over by over.
        String bowler = Teams.players(Teams.other(team)).get(10 - (over - 1) % 5);

        int roll = random.nextInt(100);
        int batRuns = 0, extraRuns = 0;
        String extraType = null;
        boolean wicket = false;
        if (roll < 4) { extraType = "wide"; extraRuns = 1; }
        else if (roll < 5) { extraType = "noball"; extraRuns = 1; batRuns = random.nextInt(2); }
        else if (roll < 10) wicket = true;
        else if (roll < 42) batRuns = 0;
        else if (roll < 74) batRuns = 1;
        else if (roll < 82) batRuns = 2;
        else if (roll < 83) batRuns = 3;
        else if (roll < 94) batRuns = 4;
        else batRuns = 6;

        score += batRuns + extraRuns;
        if (extraType == null) legal++;
        long seq = prev == null ? 1 : prev.seq() + 1;

        if (wicket) {
            wickets++;
            if (wickets < 10) striker = Math.max(striker, nonStriker) + 1;
        }
        boolean endOfOver = extraType == null && legal % 6 == 0;
        // Odd runs swap ends, and so does the end of an over. Both together cancel out.
        if ((batRuns % 2 == 1) ^ endOfOver) {
            int t = striker;
            striker = nonStriker;
            nonStriker = t;
        }
        Ball ball = new Ball(matchId, seq, game, innings, over, ballNo, team, batter, bowler, batRuns, extraRuns,
                extraType, wicket, score, wickets, legal, target, striker, nonStriker, "");
        return ball.withCommentary(Commentary.template(ball));
    }
}
