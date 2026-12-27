package com.krikbuzz.core;

import java.util.Locale;
import java.util.regex.Pattern;

/** First moderation layer: fast, works with no LLM. */
public final class AbuseFilter {
    private static final Pattern BLOCKED = Pattern.compile(
            "\\b(f+u+c+k+\\w*|f\\*+k?\\w*|shit+\\w*|bitch\\w*|bastard\\w*|asshole\\w*|idiot\\w*|moron\\w*|stupid|"
                    + "loser|scum|kill yourself|kys|chutiya\\w*|madarchod|bhenchod|behenchod|bsdk|gandu|harami)(?!\\w)");

    private AbuseFilter() {}

    public static boolean isAbusive(String text) {
        String t = text.toLowerCase(Locale.ROOT).replace('@', 'a').replace('$', 's').replace('0', 'o').replace('1', 'i');
        return BLOCKED.matcher(t).find();
    }
}
