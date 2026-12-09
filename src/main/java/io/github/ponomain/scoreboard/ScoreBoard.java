package io.github.ponomain.scoreboard;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Live football scoreboard: starts matches, updates their scores, finishes them, lists the matches
 * in progress and a team's match history. Safe for use by many threads.
 *
 * <p>Use one instance per repository. With a transactional repository, let each repository call
 * commit on its own and do not wrap calls to this class in an outer transaction (design section
 * 5.9).
 */
public final class ScoreBoard {

    private static final Comparator<Match> SUMMARY_ORDER =
            Comparator.comparingLong(Match::totalScore).reversed()
                    .thenComparing(Comparator.comparingLong(Match::startSequence).reversed());
    private static final Comparator<Match> HISTORY_ORDER =
            Comparator.comparingLong(Match::startSequence).reversed();

    private final MatchRepository repository;
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();

    /** Creates a scoreboard backed by an {@link InMemoryMatchRepository}. */
    public ScoreBoard() {
        this(new InMemoryMatchRepository());
    }

    /**
     * Creates a scoreboard backed by the given repository, which no other board may use.
     *
     * @throws NullPointerException if {@code repository} is {@code null}
     */
    public ScoreBoard(MatchRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository must not be null");
    }

    /**
     * Starts a new live match at 0-0. Team names are trimmed and compared ignoring case.
     *
     * @return the new match
     * @throws NullPointerException        if a name is {@code null}
     * @throws IllegalArgumentException    if a name is blank or both names are the same team
     * @throws TeamAlreadyPlayingException if a team is in a live match (the home team is
     *                                     reported first)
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

    private static void requireNotPlaying(String team, String teamKey, List<Match> liveMatches) {
        for (Match live : liveMatches) {
            if (live.involves(teamKey)) {
                throw new TeamAlreadyPlayingException(team, live);
            }
        }
    }

    /**
     * Sets the score of a live match. The scores are absolute, so a lower score is accepted.
     *
     * @return the updated match
     * @throws NullPointerException     if {@code id} is {@code null}
     * @throws IllegalArgumentException if a score is negative
     * @throws MatchNotFoundException   if no match has this id
     * @throws MatchNotLiveException    if the match is finished
     */
    public Match updateScore(UUID id, int homeScore, int awayScore) {
        Objects.requireNonNull(id, "id must not be null");
        if (homeScore < 0 || awayScore < 0) {
            throw new IllegalArgumentException(
                    "scores must not be negative: " + homeScore + " - " + awayScore);
        }

        lock.writeLock().lock();
        try {
            Match match = repository.findById(id).orElseThrow(() -> new MatchNotFoundException(id));
            if (!match.isLive()) {
                throw new MatchNotLiveException(match);
            }
            Match updated = match.withScore(homeScore, awayScore);
            repository.save(updated);
            return updated;
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Finishes a live match, which then leaves the summary but keeps its score.
     *
     * @return the finished match
     * @throws NullPointerException   if {@code id} is {@code null}
     * @throws MatchNotFoundException if no match has this id
     * @throws MatchNotLiveException  if the match is already finished
     */
    public Match finishMatch(UUID id) {
        Objects.requireNonNull(id, "id must not be null");

        lock.writeLock().lock();
        try {
            Match match = repository.findById(id).orElseThrow(() -> new MatchNotFoundException(id));
            if (!match.isLive()) {
                throw new MatchNotLiveException(match);
            }
            Match finished = match.finish();
            repository.save(finished);
            return finished;
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Returns the live matches, highest total score first and, for equal totals, the most recently
     * started first. The list is an unmodifiable snapshot.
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

    /**
     * Returns the team's matches, live and finished, newest first; empty for an unknown team. The
     * name is trimmed and compared ignoring case. The list is an unmodifiable snapshot.
     *
     * @throws NullPointerException     if {@code team} is {@code null}
     * @throws IllegalArgumentException if {@code team} is blank
     */
    public List<Match> findMatchesByTeam(String team) {
        String key = TeamNames.key(team);

        lock.readLock().lock();
        try {
            List<Match> history = new ArrayList<>(repository.findByTeam(key));
            history.sort(HISTORY_ORDER);
            return List.copyOf(history);
        } finally {
            lock.readLock().unlock();
        }
    }
}
