package com.krikbuzz.core;

import java.util.Locale;
import java.util.regex.Pattern;

/** Instant fallback line, plus the checks an LLM line must pass before it replaces the fallback. */
public final class Commentary {
    private static final Pattern BIG_CLAIMS =
            Pattern.compile("\\b(fifty|hundred|century|half[- ]century|hat[- ]?trick|record|milestone)\\b");

    private Commentary() {}

    public static String template(Ball b) {
        String who = b.bowler() + " to " + b.batter() + ", ";
        if (b.wicket()) return who + "OUT! A big breakthrough.";
        if ("wide".equals(b.extraType())) return who + "wide down the side, one extra.";
        if ("noball".equals(b.extraType())) return who + "no-ball, the umpire signals.";
        return who + switch (b.batRuns()) {
            case 0 -> "no run, tidy bowling.";
            case 4 -> "FOUR! Races to the rope.";
            case 6 -> "SIX! Sails into the stands.";
            case 1 -> "1 run, worked into the gap.";
            default -> b.batRuns() + " runs, good running.";
        };
    }

    public static String facts(Ball b) {
        return "bowler=" + b.bowler() + "; batter=" + b.batter() + "; runs off the bat=" + b.batRuns()
                + "; extras=" + b.extraRuns() + "; extra type=" + (b.extraType() == null ? "none" : b.extraType())
                + "; wicket=" + (b.wicket() ? "yes" : "no");
    }

    public static boolean isGrounded(String line, Ball b) {
        if (line == null || line.isBlank() || line.length() > 200 || line.contains("\n")) return false;
        if (!NumberGuard.onlyUses(line, facts(b))) return false;
        String text = line.toLowerCase(Locale.ROOT);
        if (BIG_CLAIMS.matcher(text).find()) return false;
        if (b.batRuns() != 6 && text.matches("(?s).*\\bsix(es)?\\b.*")) return false;
        if (b.batRuns() != 4 && text.matches("(?s).*\\b(four|boundary)\\b.*")) return false;
        if (!b.wicket() && text.matches("(?s).*\\b(out|wicket|bowled him|caught|lbw|stumped)\\b.*")) return false;
        for (String player : Teams.allPlayers()) {
            if (!player.equals(b.batter()) && !player.equals(b.bowler()) && line.contains(player)) return false;
        }
        return true;
    }
}
