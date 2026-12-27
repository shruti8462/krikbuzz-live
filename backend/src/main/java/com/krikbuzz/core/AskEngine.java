package com.krikbuzz.core;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * "Ask the match". The answer text is always written by this class from stored balls.
 * An LLM may only choose which Intent a question means, so it cannot invent a figure.
 */
public final class AskEngine {
    public enum Intent { SCORE, TOP_SCORER, TOP_BOWLER, RUN_RATE, TARGET, LAST_OVER, BOUNDARIES, PLAYER, UNSUPPORTED }

    public static final String REFUSAL = "I can't answer that from this match's data. "
            + "Try asking about the score, top scorer, best bowler, run rate, target, last over or a player.";

    private static final Pattern OUT_OF_SCOPE = Pattern.compile(
            "\\b(will|predict|chances?|odds|yesterday|previous|career|history|world cup|ipl|weather|toss|captain|"
                    + "stadium|venue|age|last (match|game|season|year))\\b");

    /** If a question uses any other word, the keyword rules do not trust themselves with it. */
    private static final Set<String> KNOWN = Set.of(("a an and are at balls batter batsman batting best bowler bowled "
            + "boundaries by chase crr current did does far fallen for fours from has have highest hit how in innings "
            + "is it last leading many match me most much need needed now of off on over overs rate right run runs s "
            + "score scored scorer sixes so taken target team tell the there this to top total was what whats which who "
            + "whos wicket wickets win happened lost").split(" "));

    private AskEngine() {}

    public static boolean outOfScope(String question) {
        return OUT_OF_SCOPE.matcher(question.toLowerCase(Locale.ROOT)).find();
    }

    public static String player(String question) {
        String q = " " + question.toLowerCase(Locale.ROOT).replaceAll("[^a-z]+", " ") + " ";
        for (String p : Teams.allPlayers()) {
            String[] parts = p.toLowerCase(Locale.ROOT).split(" ");
            if (q.contains(" " + p.toLowerCase(Locale.ROOT) + " ") || q.contains(" " + parts[parts.length - 1] + " ")) {
                return p;
            }
        }
        return null;
    }

    private static String team(String question) {
        String q = question.toLowerCase(Locale.ROOT);
        if (q.contains("mumbai") || q.contains("mariners")) return Teams.HOME;
        if (q.contains("chennai") || q.contains("comets")) return Teams.AWAY;
        return null;
    }

    /** Keyword rules. Returns null when unsure, so the caller can ask the LLM to classify. */
    public static Intent classify(String question) {
        if (outOfScope(question)) return Intent.UNSUPPORTED;
        String q = question.toLowerCase(Locale.ROOT).replace("'", "").replaceAll("[^a-z]+", " ").trim();
        String player = player(question);
        String names = (Teams.HOME + " " + Teams.AWAY + " " + (player == null ? "" : player)).toLowerCase(Locale.ROOT);
        Set<String> nameWords = Set.of(names.trim().split(" "));
        for (String word : q.split(" ")) {
            String bare = word.endsWith("s") ? word.substring(0, word.length() - 1) : word;
            if (!KNOWN.contains(word) && !nameWords.contains(word) && !nameWords.contains(bare)) return null;
        }
        if (player != null) return Intent.PLAYER;
        if (q.matches(".*\\b(top|highest|most|leading|best)\\b.*\\b(scorer|score|batter|batsman|runs)\\b.*")) return Intent.TOP_SCORER;
        if (q.matches(".*\\b(best|top|most)\\b.*\\b(bowler|wickets?)\\b.*")) return Intent.TOP_BOWLER;
        if (q.matches(".*\\b(run rate|crr)\\b.*")) return Intent.RUN_RATE;
        if (q.matches(".*\\b(target|need|needed|chase|to win)\\b.*")) return Intent.TARGET;
        if (q.matches(".*\\blast over\\b.*")) return Intent.LAST_OVER;
        if (q.matches(".*\\b(fours|sixes|boundaries)\\b.*")) return Intent.BOUNDARIES;
        if (q.matches(".*\\b(score|total|how many runs|wickets)\\b.*")) return Intent.SCORE;
        return null;
    }

    /** @param game every ball of the current game, in seq order */
    public static String answer(Intent intent, String question, List<Ball> game) {
        if (intent == null || intent == Intent.UNSUPPORTED) return REFUSAL;
        if (game.isEmpty()) return "No balls have been bowled yet.";
        Ball last = game.get(game.size() - 1);
        String team = team(question);
        List<Ball> mine = team == null ? game : game.stream().filter(b -> (intent == Intent.TOP_BOWLER)
                != b.battingTeam().equals(team)).toList();
        if (mine.isEmpty()) return team + " have no data for that yet in this match.";
        Ball latest = mine.get(mine.size() - 1);
        return switch (intent) {
            case SCORE -> latest.battingTeam() + " are " + latest.score() + "/" + latest.wickets() + " after "
                    + CricketRules.overs(latest.legalBalls()) + " overs.";
            case RUN_RATE -> latest.battingTeam() + "'s run rate is "
                    + CricketRules.runRate(latest.score(), latest.legalBalls()) + ".";
            case TOP_SCORER -> {
                Stats.Batter b = Stats.topScorer(mine);
                yield "The top scorer is " + b.name() + " with " + b.runs() + " off " + b.balls() + " balls.";
            }
            case TOP_BOWLER -> {
                Stats.Bowler b = Stats.bestBowler(mine);
                yield b.wickets() == 0 ? "No bowler has taken a wicket yet."
                        : "The best bowler is " + b.name() + " with " + b.wickets() + " wickets for " + b.runs() + " runs.";
            }
            case TARGET -> last.innings() == 1 ? "There is no target yet; the first innings is in progress."
                    : last.score() >= last.target() ? last.battingTeam() + " have reached the target of " + last.target() + "."
                    : last.battingTeam() + " need " + (last.target() - last.score()) + " more runs from "
                    + (CricketRules.OVERS * 6 - last.legalBalls()) + " balls (target " + last.target() + ").";
            case LAST_OVER -> {
                int done = latest.legalBalls() / 6;
                if (done == 0) yield "No over has been completed yet in this innings.";
                int runs = mine.stream().filter(b -> b.innings() == latest.innings() && b.over() == done)
                        .mapToInt(Ball::runs).sum();
                yield "Over " + done + " went for " + runs + " runs.";
            }
            case BOUNDARIES -> "There have been " + mine.stream().filter(b -> b.batRuns() == 4).count()
                    + " fours and " + mine.stream().filter(b -> b.batRuns() == 6).count() + " sixes.";
            case PLAYER -> {
                String name = player(question);
                if (name == null) yield REFUSAL;
                String bat = Stats.batting(game).stream().filter(s -> s.name().equals(name)).findFirst()
                        .map(s -> name + " has " + s.runs() + " off " + s.balls() + " balls (" + s.fours() + " fours, "
                                + s.sixes() + " sixes)" + (s.out() ? ", out. " : ". ")).orElse("");
                String bowl = Stats.bowling(game).stream().filter(s -> s.name().equals(name)).findFirst()
                        .map(s -> name + " has bowled " + CricketRules.overs(s.legalBalls()) + " overs, taking "
                                + s.wickets() + " wickets for " + s.runs() + " runs.").orElse("");
                yield (bat + bowl).isBlank() ? name + " has not batted or bowled yet." : (bat + bowl).trim();
            }
            default -> REFUSAL;
        };
    }
}
