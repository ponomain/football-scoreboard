package io.github.ponomain.scoreboard;

import java.io.Serial;
import java.util.Objects;
import java.util.UUID;

/**
 * Thrown when no match exists for a given id.
 */
public class MatchNotFoundException extends ScoreBoardException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * @param id the id that was not found; only its text is kept, in the message
     * @throws NullPointerException if {@code id} is {@code null}
     */
    public MatchNotFoundException(UUID id) {
        super("Match not found: " + Objects.requireNonNull(id, "id must not be null"));
    }
}
