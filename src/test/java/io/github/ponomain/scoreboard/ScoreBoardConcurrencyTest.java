package io.github.ponomain.scoreboard;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** Threads start together on a gate; the timeout only guards against a hang. */
class ScoreBoardConcurrencyTest {

    private static final long TIMEOUT_SECONDS = 30;

    private final ScoreBoard board = new ScoreBoard();

    @Test
    void onlyOneConcurrentStartForTheSameTeamWins() throws Exception {
        int threads = 32;
        List<Callable<Match>> tasks = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            String away = "Team" + i;
            tasks.add(() -> board.startMatch("Spain", away));
        }

        List<Match> started = new ArrayList<>();
        List<TeamAlreadyPlayingException> rejected = new ArrayList<>();
        for (Future<Match> future : runTogether(tasks)) {
            try {
                started.add(future.get());
            } catch (ExecutionException e) {
                if (!(e.getCause() instanceof TeamAlreadyPlayingException playing)) {
                    throw e;
                }
                rejected.add(playing);
            }
        }

        assertThat(started).hasSize(1);
        String winnerId = started.getFirst().id().toString();
        assertThat(rejected).hasSize(threads - 1)
                .allSatisfy(e -> assertThat(e).hasMessageContaining(winnerId));
        assertThat(board.getSummary()).containsExactly(started.getFirst());
    }

    // Guards against lost writes in storage; the races on shared teams are the other tests.
    @Test
    void concurrentUpdatesOfDifferentMatchesAreNotLost() throws Exception {
        int threads = 16;
        int updates = 1_000;
        List<Match> expected = new ArrayList<>();
        List<Callable<Match>> tasks = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            Match match = board.startMatch("Home" + i, "Away" + i);
            int away = (i * 7) % threads; // distinct totals, not in start order
            expected.add(match.withScore(updates, away));
            tasks.add(() -> {
                Match last = match;
                for (int home = 1; home <= updates; home++) {
                    last = board.updateScore(match.id(), home, away);
                }
                return last;
            });
        }

        List<Match> results = new ArrayList<>();
        for (Future<Match> future : runTogether(tasks)) {
            results.add(future.get());
        }

        assertThat(results).containsExactlyElementsOf(expected);
        assertThat(board.getSummary()).containsExactlyElementsOf(expected.stream()
                .sorted(Comparator.comparingLong(Match::totalScore).reversed())
                .toList());
    }

    @Test
    void readersSeeOnlySortedLiveMatchesWhileWritersRun() throws Exception {
        int writers = 4;
        int readers = 4;
        int rounds = 50;
        int updates = 10;
        AtomicInteger writersLeft = new AtomicInteger(writers);
        AtomicBoolean writing = new AtomicBoolean(true);
        AtomicInteger reads = new AtomicInteger();
        Queue<String> failures = new ConcurrentLinkedQueue<>();
        List<Callable<Match>> tasks = new ArrayList<>();
        for (int w = 0; w < writers; w++) {
            int writer = w;
            tasks.add(() -> {
                try {
                    Match last = null;
                    for (int round = 0; round < rounds; round++) {
                        if (last != null) {
                            board.finishMatch(last.id());
                        }
                        last = board.startMatch("Home" + writer, "Away" + writer);
                        for (int home = 1; home <= updates; home++) {
                            last = board.updateScore(last.id(), home, (writer + round) % 3);
                        }
                    }
                    return last;
                } finally {
                    if (writersLeft.decrementAndGet() == 0) {
                        writing.set(false);
                    }
                }
            });
        }
        for (int r = 0; r < readers; r++) {
            tasks.add(() -> {
                do {
                    List<Match> summary = board.getSummary();
                    reads.incrementAndGet();
                    String problem = problemIn(summary);
                    if (problem != null) {
                        failures.add(problem + ": " + summary);
                    }
                } while (writing.get() && !Thread.currentThread().isInterrupted());
                return null;
            });
        }

        List<Future<Match>> futures = runTogether(tasks);
        List<Match> lastMatches = new ArrayList<>();
        for (int w = 0; w < writers; w++) {
            lastMatches.add(futures.get(w).get());
        }
        for (Future<Match> reader : futures.subList(writers, futures.size())) {
            reader.get();
        }

        assertThat(failures).isEmpty();
        assertThat(reads.get()).isGreaterThanOrEqualTo(readers);
        List<Match> summary = board.getSummary();
        assertThat(summary).containsExactlyInAnyOrderElementsOf(lastMatches);
        assertThat(problemIn(summary)).isNull();
    }

    @Test
    void anotherThreadCanWriteAfterRejectedWrites() throws Exception {
        Match live = board.startMatch("Spain", "Brazil");
        Match finished = board.finishMatch(board.startMatch("Chile", "Italy").id());
        UUID unknown = UUID.randomUUID();

        assertThatThrownBy(() -> board.startMatch("Brazil", "Peru"))
                .isInstanceOf(TeamAlreadyPlayingException.class);
        assertThatThrownBy(() -> board.updateScore(unknown, 1, 0))
                .isInstanceOf(MatchNotFoundException.class);
        assertThatThrownBy(() -> board.finishMatch(unknown))
                .isInstanceOf(MatchNotFoundException.class);
        assertThatThrownBy(() -> board.updateScore(finished.id(), 1, 0))
                .isInstanceOf(MatchNotLiveException.class);
        assertThatThrownBy(() -> board.finishMatch(finished.id()))
                .isInstanceOf(MatchNotLiveException.class);

        List<Callable<Match>> update = List.of(() -> board.updateScore(live.id(), 1, 0));
        Match updated = runTogether(update).getFirst().get();

        assertThat(updated).isEqualTo(live.withScore(1, 0));
        assertThat(board.getSummary()).containsExactly(updated);
    }

    /** Returns what breaks the summary rules, or {@code null}. */
    private static String problemIn(List<Match> summary) {
        Set<String> teams = new HashSet<>();
        for (int i = 0; i < summary.size(); i++) {
            Match match = summary.get(i);
            if (!match.isLive()) {
                return "finished match listed";
            }
            if (!teams.add(TeamNames.key(match.homeTeam()))
                    || !teams.add(TeamNames.key(match.awayTeam()))) {
                return "team listed twice";
            }
            if (i > 0 && !listedBefore(summary.get(i - 1), match)) {
                return "out of order";
            }
        }
        return null;
    }

    private static boolean listedBefore(Match first, Match second) {
        return first.totalScore() > second.totalScore()
                || first.totalScore() == second.totalScore()
                        && first.startSequence() > second.startSequence();
    }

    /** Runs every task on its own thread, released at once, and waits for all to finish. */
    private static <T> List<Future<T>> runTogether(List<Callable<T>> tasks)
            throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        try {
            CountDownLatch ready = new CountDownLatch(tasks.size());
            CountDownLatch gate = new CountDownLatch(1);
            List<Future<T>> futures = new ArrayList<>();
            for (Callable<T> task : tasks) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    gate.await();
                    return task.call();
                }));
            }
            assertThat(ready.await(TIMEOUT_SECONDS, SECONDS)).as("threads ready").isTrue();
            gate.countDown();
            pool.shutdown();
            assertThat(pool.awaitTermination(TIMEOUT_SECONDS, SECONDS)).as("tasks done").isTrue();
            return futures;
        } finally {
            pool.shutdownNow();
        }
    }
}
