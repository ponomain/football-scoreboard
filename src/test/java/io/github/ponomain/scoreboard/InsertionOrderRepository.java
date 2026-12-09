package io.github.ponomain.scoreboard;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Test repository whose {@code findLive()} and {@code findByTeam()} list matches oldest first, in
 * the order they were first saved, so a result that lacks the "most recently started first" order
 * fails every time, not by chance.
 */
final class InsertionOrderRepository implements MatchRepository {

    private final Map<UUID, Match> matches = new LinkedHashMap<>();
    private final AtomicLong startSequence = new AtomicLong();

    @Override
    public long nextStartSequence() {
        return startSequence.incrementAndGet();
    }

    @Override
    public void save(Match match) {
        matches.put(match.id(), match);
    }

    @Override
    public Optional<Match> findById(UUID id) {
        return Optional.ofNullable(matches.get(id));
    }

    @Override
    public List<Match> findLive() {
        return matches.values().stream().filter(Match::isLive).toList();
    }

    @Override
    public List<Match> findByTeam(String teamKey) {
        return matches.values().stream()
                .filter(match -> match.involves(teamKey))
                .toList();
    }
}
