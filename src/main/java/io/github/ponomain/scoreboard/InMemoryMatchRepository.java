package io.github.ponomain.scoreboard;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * {@link MatchRepository} that keeps matches in memory. Each method is thread-safe on its own;
 * compound operations are made atomic by the owning {@link ScoreBoard}. The first start sequence
 * is {@code 1}.
 */
public final class InMemoryMatchRepository implements MatchRepository {

    private final Map<UUID, Match> matches = new ConcurrentHashMap<>();
    private final AtomicLong startSequence = new AtomicLong();

    @Override
    public long nextStartSequence() {
        return startSequence.incrementAndGet();
    }

    @Override
    public void save(Match match) {
        Objects.requireNonNull(match, "match must not be null");
        matches.put(match.id(), match);
    }

    @Override
    public Optional<Match> findById(UUID id) {
        Objects.requireNonNull(id, "id must not be null");
        return Optional.ofNullable(matches.get(id));
    }

    @Override
    public List<Match> findLive() {
        return matches.values().stream().filter(Match::isLive).toList();
    }

    @Override
    public List<Match> findByTeam(String teamKey) {
        Objects.requireNonNull(teamKey, "teamKey must not be null");
        return matches.values().stream()
                .filter(match -> match.involves(teamKey))
                .toList();
    }
}
