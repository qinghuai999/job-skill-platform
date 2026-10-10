package com.jobskill.job.repository;

import java.util.Locale;

/**
 * Builds LIKE patterns from text typed by a user.
 *
 * <p>The value is always bound as a parameter, so this is not about SQL injection. It is about
 * meaning: {@code %} and {@code _} are wildcards inside a LIKE pattern, and a user searching for
 * "100%" or "c_sharp" means those characters literally.
 */
public final class LikePattern {

    /** Used with {@code LIKE ... ESCAPE '!'}. Not a backslash, which MySQL also treats as a string escape. */
    public static final char ESCAPE = '!';

    private LikePattern() {
    }

    /** A lower-case pattern matching any value that contains {@code text}; compare it with {@code LOWER(column)}. */
    public static String containsIgnoreCase(String text) {
        return "%" + escape(text.toLowerCase(Locale.ROOT)) + "%";
    }

    /**
     * A lower-case pattern matching a value in which some word <em>starts with</em> {@code text}.
     * Compare it with the value in lower case and prefixed with one space, so that the first word
     * is preceded by a space like every other word.
     */
    public static String wordPrefixIgnoreCase(String text) {
        return "% " + escape(text.toLowerCase(Locale.ROOT)) + "%";
    }

    /**
     * A lower-case pattern matching a value that contains {@code text} as whole words. Compare it
     * with the value in lower case and wrapped in one space on each side.
     */
    public static String wholeWordsIgnoreCase(String text) {
        return "% " + escape(text.toLowerCase(Locale.ROOT)) + " %";
    }

    static String escape(String text) {
        StringBuilder escaped = new StringBuilder(text.length() + 4);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == ESCAPE || c == '%' || c == '_') {
                escaped.append(ESCAPE);
            }
            escaped.append(c);
        }
        return escaped.toString();
    }
}
