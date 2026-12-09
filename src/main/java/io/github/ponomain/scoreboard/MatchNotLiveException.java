package io.github.ponomain.scoreboard;

import java.io.Serial;

/**
 * Thrown when an operation needs a live match but the match is already finished.
 */
public class MatchNotLiveException extends ScoreBoardException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * @param match the match that is not live; only its description is kept, in the message
     */
    public MatchNotLiveException(Match match) {
        super("Match is not live: " + match + " (id " + match.id() + ", "
                + match.status() + ")");
    }
}
