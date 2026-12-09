package io.github.ponomain.scoreboard;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Storage for matches. It only stores and returns matches; the rules and the lock live in
 * {@link ScoreBoard}, and one repository instance serves exactly one board. Matches are never
 * removed.
 */
public interface MatchRepository {

    /** Returns the next start sequence number; values are strictly increasing. */
    long nextStartSequence();

    /** Inserts the match, or replaces the stored match with the same id. */
    void save(Match match);

    /** Returns the match with the given id, if there is one. */
    Optional<Match> findById(UUID id);

    /** Returns an unmodifiable copy of the {@link MatchStatus#LIVE} matches, in any order. */
    List<Match> findLive();

    /**
     * Returns an unmodifiable copy of the matches in which the team with this {@link TeamNames#key
     * key} plays, home or away, live and finished, in any order.
     */
    List<Match> findByTeam(String teamKey);
}
