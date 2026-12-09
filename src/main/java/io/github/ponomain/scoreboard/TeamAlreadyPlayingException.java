package io.github.ponomain.scoreboard;

import java.io.Serial;

/**
 * Thrown when a team is asked to start a match while it is already in a live match.
 */
public class TeamAlreadyPlayingException extends ScoreBoardException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * @param team      the team that is already playing
     * @param liveMatch the live match the team is in; only its description is kept, in the message
     */
    public TeamAlreadyPlayingException(String team, Match liveMatch) {
        super("Team '" + team + "' is already playing in a live match: " + liveMatch
                + " (id " + liveMatch.id() + ")");
    }
}
