package io.github.ponomain.scoreboard;

/**
 * Lifecycle state of a match.
 */
public enum MatchStatus {
    /** The match is in progress and appears in the summary. */
    LIVE,
    /** The match is over; {@code ScoreBoard} rejects further updates. */
    FINISHED
}
