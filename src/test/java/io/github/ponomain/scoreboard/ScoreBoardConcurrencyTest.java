package io.github.ponomain.scoreboard;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

/** Threads start together on a gate; the timeout only guards against a hang. */
class ScoreBoardConcurrencyTest {

    private static final long TIMEOUT_SECONDS = 30;
    private static final Comparator<Match> SUMMARY_ORDER = Comparator
            .comparingLong(Match::totalScore).thenComparingLong(Match::startSequence).reversed();

    private final ScoreBoard board = new ScoreBoard();

    @Test
    void onlyOneConcurrentStartForTheSameTeamWins() throws Exception {
        List<Callable<Match>> tasks = new ArrayList<>();
        for (int i = 0; i < 32; i++) {
            String away = "Team" + i;
            tasks.add(() -> board.startMatch("Spain", away));
        }

        List<Match> started = new ArrayList<>();
        for (Future<Match> future : runTogether(tasks)) {
            try {
                started.add(future.get());
            } catch (ExecutionException e) {
                assertThat(e.getCause()).isInstanceOf(TeamAlreadyPlayingException.class);
            }
        }

        assertThat(started).hasSize(1);
        assertThat(board.getSummary()).containsExactlyElementsOf(started);
    }

    @Test
    void readersSeeConsistentSummariesAndNoUpdateIsLost() throws Exception {
        int writers = 4;
        AtomicInteger writersLeft = new AtomicInteger(writers);
        Queue<List<Match>> inconsistent = new ConcurrentLinkedQueue<>();
        List<Callable<Match>> tasks = new ArrayList<>();
        for (int w = 0; w < writers; w++) {
            String home = "Home" + w;
            String away = "Away" + w;
            tasks.add(() -> {
                try {
                    Match last = board.startMatch(home, away);
                    for (int round = 0; round < 50; round++) {
                        board.finishMatch(last.id());
                        last = board.startMatch(home, away);
                        for (int goals = 1; goals <= 10; goals++) {
                            last = board.updateScore(last.id(), goals, round % 3);
                        }
                    }
                    return last;
                } finally {
                    writersLeft.decrementAndGet();
                }
            });
        }
        for (int r = 0; r < 4; r++) {
            tasks.add(() -> {
                do {
                    List<Match> summary = board.getSummary();
                    if (!isConsistent(summary)) {
                        inconsistent.add(summary);
                    }
                } while (writersLeft.get() > 0 && !Thread.currentThread().isInterrupted());
                return null;
            });
        }

        List<Match> lastMatches = new ArrayList<>();
        for (Future<Match> future : runTogether(tasks)) {
            Match last = future.get();
            if (last != null) {
                lastMatches.add(last);
            }
        }

        assertThat(inconsistent).isEmpty();
        assertThat(board.getSummary()).containsExactlyInAnyOrderElementsOf(lastMatches);
    }

    @Test
    void rejectedWritesReleaseTheLock() throws Exception {
        Match live = board.startMatch("Spain", "Brazil");
        Match finished = board.finishMatch(board.startMatch("Chile", "Italy").id());
        UUID unknown = UUID.randomUUID();
        List<ThrowingCallable> rejected = List.of(
                () -> board.startMatch("Brazil", "Peru"),
                () -> board.updateScore(unknown, 1, 0),
                () -> board.finishMatch(unknown),
                () -> board.updateScore(finished.id(), 1, 0),
                () -> board.finishMatch(finished.id()));
        rejected.forEach(call -> assertThatThrownBy(call).isInstanceOf(ScoreBoardException.class));

        List<Callable<Match>> update = List.of(() -> board.updateScore(live.id(), 1, 0));
        Match updated = runTogether(update).getFirst().get();

        assertThat(updated).isEqualTo(live.withScore(1, 0));
    }

    /** Live matches only, no team listed twice, in summary order. */
    private static boolean isConsistent(List<Match> summary) {
        long teams = summary.stream()
                .flatMap(match -> Stream.of(match.homeTeam(), match.awayTeam()))
                .distinct()
                .count();
        return summary.stream().allMatch(Match::isLive)
                && teams == 2L * summary.size()
                && summary.equals(summary.stream().sorted(SUMMARY_ORDER).toList());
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
