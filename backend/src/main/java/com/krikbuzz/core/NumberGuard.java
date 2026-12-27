package com.krikbuzz.core;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Rejects generated text containing any number that is not present in the source facts. */
public final class NumberGuard {
    private static final Pattern NUMBER = Pattern.compile("\\d+(\\.\\d+)?");

    private NumberGuard() {}

    public static boolean onlyUses(String text, String facts) {
        Set<String> allowed = new HashSet<>();
        Matcher f = NUMBER.matcher(facts);
        while (f.find()) allowed.add(f.group());
        Matcher t = NUMBER.matcher(text);
        while (t.find()) if (!allowed.contains(t.group())) return false;
        return true;
    }
}
