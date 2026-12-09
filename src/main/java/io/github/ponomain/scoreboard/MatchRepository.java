package io.github.ponomain.scoreboard;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Storage for matches. A repository instance serves exactly one {@code ScoreBoard}: the rules
 * (validation, "team already playing", status transitions, ordering) and the lock live in
 * {@code ScoreBoard}, so two boards over the same repository instance are not protected against
 * each other. An implementation only stores and returns matches; matches are never removed.
 */
public interface MatchRepository {

    /**
     * Returns the next start sequence number. Values are strictly increasing across calls on the
     * same repository, so a higher value means a more recently started match.
     */
    long nextStartSequence();

    /**
     * Inserts the match, or replaces the stored match with the same {@link Match#id() id}.
     *
     * @throws NullPointerException if {@code match} is {@code null}
     */
    void save(Match match);

    /**
     * Returns the match with the given id, or an empty {@code Optional} if there is none.
     *
     * @throws NullPointerException if {@code id} is {@code null}
     */
    Optional<Match> findById(UUID id);

    /**
     * Returns the matches whose status is {@link MatchStatus#LIVE}, in no particular order. The
     * result is an unmodifiable copy, not a live view: later saves do not change it. A consistent
     * view across concurrent saves is the caller's job ({@code ScoreBoard} holds its lock).
     */
    List<Match> findLive();
}
