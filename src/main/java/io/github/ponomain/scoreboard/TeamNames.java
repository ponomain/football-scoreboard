package io.github.ponomain.scoreboard;

import java.util.Locale;
import java.util.Objects;

/**
 * Normalisation of team names: a display form for showing and a key for comparing.
 */
public final class TeamNames {

    private TeamNames() {
    }

    /**
     * Returns the name to show: the given name with surrounding whitespace removed, case kept.
     *
     * @throws NullPointerException     if {@code name} is {@code null}
     * @throws IllegalArgumentException if {@code name} is empty or blank
     */
    public static String displayName(String name) {
        Objects.requireNonNull(name, "team name must not be null");
        String trimmed = name.strip();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("team name must not be blank");
        }
        return trimmed;
    }

    /**
     * Returns the name to compare by: trimmed and lower-cased with {@link Locale#ROOT}, so the
     * result does not depend on the JVM default locale.
     *
     * @throws NullPointerException     if {@code name} is {@code null}
     * @throws IllegalArgumentException if {@code name} is empty or blank
     */
    public static String key(String name) {
        return displayName(name).toLowerCase(Locale.ROOT);
    }
}
