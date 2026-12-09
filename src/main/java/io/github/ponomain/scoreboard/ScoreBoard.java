package io.github.ponomain.scoreboard;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Live football scoreboard: starts matches and lists the matches in progress.
 *
 * <p>The rules (validation, "team already playing", ordering) live here, not in the
 * {@link MatchRepository}, so every storage behaves the same.
 *
 * <p>Thread-safety: an instance is safe for use by many threads. Writes take a write lock and
 * reads a read lock of one {@link ReentrantReadWriteLock}, so a check and the save that depends on
 * it cannot interleave with another write. The lock belongs to this instance: use one
 * {@code ScoreBoard} per repository instance, as two boards over the same repository are not
 * protected against each other. With a transactional repository, let every repository call commit
 * on its own and do not wrap calls to this class in an outer transaction (design section 5.9):
 * the lock is released before an outer transaction would commit.
 */
public final class ScoreBoard {

    private static final Comparator<Match> SUMMARY_ORDER =
            Comparator.comparingLong(Match::totalScore).reversed()
                    .thenComparing(Comparator.comparingLong(Match::startSequence).reversed());

    private final MatchRepository repository;
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();

    /**
     * Creates a scoreboard backed by a new {@link InMemoryMatchRepository}.
     */
    public ScoreBoard() {
        this(new InMemoryMatchRepository());
    }

    /**
     * Creates a scoreboard backed by the given repository. The repository must not be shared with
     * another {@code ScoreBoard}.
     *
     * @throws NullPointerException if {@code repository} is {@code null}
     */
    public ScoreBoard(MatchRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository must not be null");
    }

    /**
     * Starts a new match at 0-0 with status {@link MatchStatus#LIVE}. Team names are stored
     * trimmed and compared case-insensitively (see {@link TeamNames#key(String)}). A start rejected
     * by validation or because a team is already playing saves nothing and does not use up a start
     * sequence number. If both teams are already playing, the exception names the home team.
     *
     * @param homeTeam home team name
     * @param awayTeam away team name
     * @return the saved match, with a new id and the next start sequence
     * @throws NullPointerException        if a team name is {@code null}
     * @throws IllegalArgumentException    if a team name is blank, or both names denote the same
     *                                     team
     * @throws TeamAlreadyPlayingException if either team is already in a live match
     */
    public Match startMatch(String homeTeam, String awayTeam) {
        String home = TeamNames.displayName(homeTeam);
        String away = TeamNames.displayName(awayTeam);
        String homeKey = TeamNames.key(home);
        String awayKey = TeamNames.key(away);
        if (homeKey.equals(awayKey)) {
            throw new IllegalArgumentException(
                    "a team cannot play itself: '" + home + "' vs '" + away + "'");
        }

        lock.writeLock().lock();
        try {
            List<Match> liveMatches = repository.findLive();
            requireNotPlaying(home, homeKey, liveMatches);
            requireNotPlaying(away, awayKey, liveMatches);
            Match match = new Match(UUID.randomUUID(), home, away, 0, 0, MatchStatus.LIVE,
                    repository.nextStartSequence());
            repository.save(match);
            return match;
        } finally {
            lock.writeLock().unlock();
        }
    }

    /** Fails with the live match of the team, if any. Called for the home team first. */
    private static void requireNotPlaying(String team, String teamKey, List<Match> liveMatches) {
        for (Match live : liveMatches) {
            if (live.involves(teamKey)) {
                throw new TeamAlreadyPlayingException(team, live);
            }
        }
    }

    /**
     * Returns the live matches ordered by total score, highest first; matches with the same total
     * are ordered by start, most recently started first. Finished matches are not included.
     *
     * @return an unmodifiable snapshot; empty if no match is live
     */
    public List<Match> getSummary() {
        lock.readLock().lock();
        try {
            List<Match> live = new ArrayList<>(repository.findLive());
            live.sort(SUMMARY_ORDER);
            return List.copyOf(live);
        } finally {
            lock.readLock().unlock();
        }
    }
}
