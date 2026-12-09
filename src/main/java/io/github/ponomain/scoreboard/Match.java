package io.github.ponomain.scoreboard;

import java.util.Objects;
import java.util.UUID;

/**
 * Immutable snapshot of a match. An update produces a new value; nothing is changed in place.
 *
 * @param id            identity of the match
 * @param homeTeam      home team name; stored trimmed, not blank
 * @param awayTeam      away team name; stored trimmed, not blank
 * @param homeScore     home team goals, not negative
 * @param awayScore     away team goals, not negative
 * @param status        lifecycle state
 * @param startSequence strictly increasing number given when the match started; a higher value
 *                      means a more recently started match
 */
public record Match(
        UUID id,
        String homeTeam,
        String awayTeam,
        int homeScore,
        int awayScore,
        MatchStatus status,
        long startSequence) {

    /**
     * @throws NullPointerException     if {@code id}, {@code homeTeam}, {@code awayTeam} or
     *                                  {@code status} is {@code null}
     * @throws IllegalArgumentException if a team name is blank or a score is negative
     */
    public Match {
        Objects.requireNonNull(id, "id must not be null");
        homeTeam = TeamNames.displayName(homeTeam);
        awayTeam = TeamNames.displayName(awayTeam);
        Objects.requireNonNull(status, "status must not be null");
        if (homeScore < 0 || awayScore < 0) {
            throw new IllegalArgumentException(
                    "scores must not be negative: " + homeScore + " - " + awayScore);
        }
    }

    /**
     * Returns the sum of both scores as a {@code long}, so two {@code int} scores cannot overflow.
     */
    public long totalScore() {
        return (long) homeScore + awayScore;
    }

    /**
     * Returns {@code true} if the match is {@link MatchStatus#LIVE}.
     */
    public boolean isLive() {
        return status == MatchStatus.LIVE;
    }

    /**
     * Returns a copy with the given scores; id, teams, status and sequence are kept.
     *
     * @throws IllegalArgumentException if a score is negative
     */
    public Match withScore(int homeScore, int awayScore) {
        return new Match(id, homeTeam, awayTeam, homeScore, awayScore, status, startSequence);
    }

    /**
     * Returns a copy with status {@link MatchStatus#FINISHED}; everything else is kept.
     */
    public Match finish() {
        return new Match(id, homeTeam, awayTeam, homeScore, awayScore, MatchStatus.FINISHED,
                startSequence);
    }

    /**
     * Returns {@code true} if either team has the given comparison key (see
     * {@link TeamNames#key(String)}).
     *
     * @param teamKey an already normalised team key
     * @throws NullPointerException if {@code teamKey} is {@code null}
     */
    public boolean involves(String teamKey) {
        Objects.requireNonNull(teamKey, "teamKey must not be null");
        return TeamNames.key(homeTeam).equals(teamKey) || TeamNames.key(awayTeam).equals(teamKey);
    }

    /**
     * Returns the match as {@code "Mexico 0 - Canada 5"}.
     */
    @Override
    public String toString() {
        return homeTeam + " " + homeScore + " - " + awayTeam + " " + awayScore;
    }
}
