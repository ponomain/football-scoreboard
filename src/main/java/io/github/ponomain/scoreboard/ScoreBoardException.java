package io.github.ponomain.scoreboard;

import java.io.Serial;

/**
 * Base class of the scoreboard's domain errors, so a caller can map all of them in one place.
 */
public class ScoreBoardException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates an exception with the given message.
     *
     * @param message what went wrong, naming the match or team involved
     */
    protected ScoreBoardException(String message) {
        super(message);
    }
}
