package io.github.ponomain.scoreboard;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Objects;

/**
 * Normalisation of team names: a display form for showing and a key for comparing.
 */
public final class TeamNames {

    private TeamNames() {
    }

    /**
     * Returns the name to show: the given name with surrounding whitespace, including no-break
     * spaces, removed and characters composed to Unicode NFC; inner characters and case kept.
     *
     * @throws NullPointerException     if {@code name} is {@code null}
     * @throws IllegalArgumentException if {@code name} is empty or blank
     */
    public static String displayName(String name) {
        Objects.requireNonNull(name, "team name must not be null");
        int start = 0;
        int end = name.length();
        while (start < end && isSpace(name.charAt(start))) {
            start++;
        }
        while (end > start && isSpace(name.charAt(end - 1))) {
            end--;
        }
        if (start == end) {
            throw new IllegalArgumentException("team name must not be blank");
        }
        return Normalizer.normalize(name.substring(start, end), Normalizer.Form.NFC);
    }

    /**
     * Returns the name to compare by: the {@linkplain #displayName display name} lower-cased with
     * {@link Locale#ROOT}, so the result does not depend on the JVM default locale.
     *
     * @throws NullPointerException     if {@code name} is {@code null}
     * @throws IllegalArgumentException if {@code name} is empty or blank
     */
    public static String key(String name) {
        return Normalizer.normalize(displayName(name).toLowerCase(Locale.ROOT), Normalizer.Form.NFC);
    }

    private static boolean isSpace(char c) {
        return Character.isWhitespace(c) || c == '\u00A0' || c == '\u2007' || c == '\u202F';
    }
}
