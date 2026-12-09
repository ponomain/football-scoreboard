package io.github.ponomain.scoreboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ScoreBoardTest {

    /** Repository whose {@code findLive()} lists matches in the order they were first saved. */
    private static final class InsertionOrderRepository implements MatchRepository {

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
    }

    @Test
    void constructorRejectsNullRepository() {
        assertThatNullPointerException()
                .isThrownBy(() -> new ScoreBoard(null))
                .withMessageContaining("repository");
    }

    @Nested
    class StartMatch {

        private final ScoreBoard board = new ScoreBoard();

        @Test
        void newMatchIsLiveAtNilNilWithTrimmedNamesAndId() {
            Match match = board.startMatch("  Mexico ", " Canada");

            assertThat(match.id()).isNotNull();
            assertThat(match.homeTeam()).isEqualTo("Mexico");
            assertThat(match.awayTeam()).isEqualTo("Canada");
            assertThat(match.homeScore()).isZero();
            assertThat(match.awayScore()).isZero();
            assertThat(match.status()).isEqualTo(MatchStatus.LIVE);
        }

        @Test
        void newMatchAppearsInSummary() {
            Match match = board.startMatch("Mexico", "Canada");

            assertThat(board.getSummary()).containsExactly(match);
        }

        @Test
        void newMatchIsSavedInGivenRepository() {
            InMemoryMatchRepository repository = new InMemoryMatchRepository();
            ScoreBoard boardWithRepository = new ScoreBoard(repository);

            Match match = boardWithRepository.startMatch("Mexico", "Canada");

            assertThat(repository.findById(match.id())).contains(match);
        }

        @Test
        void startSequencesIncreaseWithEachStart() {
            Match first = board.startMatch("Mexico", "Canada");
            Match second = board.startMatch("Spain", "Brazil");

            assertThat(second.startSequence()).isGreaterThan(first.startSequence());
        }

        @ParameterizedTest
        @ValueSource(strings = {"", " ", "\t\n"})
        void rejectsBlankHomeTeam(String blank) {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> board.startMatch(blank, "Canada"))
                    .withMessageContaining("blank");
        }

        @ParameterizedTest
        @ValueSource(strings = {"", " ", "\t\n"})
        void rejectsBlankAwayTeam(String blank) {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> board.startMatch("Mexico", blank))
                    .withMessageContaining("blank");
        }

        @Test
        void rejectsNullHomeTeam() {
            assertThatNullPointerException()
                    .isThrownBy(() -> board.startMatch(null, "Canada"))
                    .withMessageContaining("team name");
        }

        @Test
        void rejectsNullAwayTeam() {
            assertThatNullPointerException()
                    .isThrownBy(() -> board.startMatch("Mexico", null))
                    .withMessageContaining("team name");
        }

        @Test
        void rejectsSameTeamOnBothSidesComparedByKey() {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> board.startMatch("Spain", " spain "))
                    .withMessageContaining("Spain");
        }

        @Test
        void rejectsTeamAlreadyPlayingSpelledDifferently() {
            Match live = board.startMatch("Spain", "Brazil");

            assertThatThrownBy(() -> board.startMatch("spain", "Italy"))
                    .isInstanceOf(TeamAlreadyPlayingException.class)
                    .hasMessageContaining("'spain'")
                    .hasMessageContaining(live.id().toString());
        }

        @Test
        void rejectsHomeTeamThatIsLiveAsAwayTeam() {
            Match live = board.startMatch("Spain", "Brazil");

            assertThatThrownBy(() -> board.startMatch("Brazil", "Chile"))
                    .isInstanceOf(TeamAlreadyPlayingException.class)
                    .hasMessageContaining("'Brazil'")
                    .hasMessageContaining(live.id().toString());
        }

        @Test
        void rejectsAwayTeamThatIsLiveAsHomeTeam() {
            Match live = board.startMatch("Spain", "Brazil");

            assertThatThrownBy(() -> board.startMatch("Chile", "SPAIN"))
                    .isInstanceOf(TeamAlreadyPlayingException.class)
                    .hasMessageContaining("'SPAIN'")
                    .hasMessageContaining(live.id().toString());
        }

        @Test
        void rejectsAwayTeamThatIsLiveAsAwayTeam() {
            Match live = board.startMatch("Spain", "Brazil");

            assertThatThrownBy(() -> board.startMatch("Chile", "brazil"))
                    .isInstanceOf(TeamAlreadyPlayingException.class)
                    .hasMessageContaining("'brazil'")
                    .hasMessageContaining(live.id().toString());
        }

        @Test
        void namesTheHomeTeamWhenBothTeamsAreLiveInDifferentMatches() {
            Match spainMatch = board.startMatch("Spain", "Brazil");
            board.startMatch("Italy", "Chile");

            assertThatThrownBy(() -> board.startMatch("Chile", "Spain"))
                    .isInstanceOf(TeamAlreadyPlayingException.class)
                    .hasMessageContaining("'Chile'")
                    .hasMessageNotContaining(spainMatch.id().toString());
        }

        @Test
        void sameTeamOnBothSidesIsRejectedEvenIfTheTeamIsLive() {
            board.startMatch("Spain", "Brazil");

            assertThatIllegalArgumentException()
                    .isThrownBy(() -> board.startMatch("Spain", " spain "));
        }

        @Test
        void allowsTeamWhoseEarlierMatchIsFinished() {
            InMemoryMatchRepository repository = new InMemoryMatchRepository();
            repository.save(new Match(UUID.randomUUID(), "Spain", "Brazil", 1, 0,
                    MatchStatus.FINISHED, repository.nextStartSequence()));
            ScoreBoard boardWithHistory = new ScoreBoard(repository);

            Match match = boardWithHistory.startMatch("Spain", "Italy");

            assertThat(boardWithHistory.getSummary()).containsExactly(match);
        }

        @Test
        void rejectedStartSavesNothing() {
            Match live = board.startMatch("Spain", "Brazil");
            List<Match> before = board.getSummary();

            assertThatThrownBy(() -> board.startMatch("Brazil", "Chile"))
                    .isInstanceOf(TeamAlreadyPlayingException.class);
            assertThatThrownBy(() -> board.startMatch("Chile", " chile"))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> board.startMatch("Chile", " "))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> board.startMatch(null, "Chile"))
                    .isInstanceOf(NullPointerException.class);

            assertThat(board.getSummary()).isEqualTo(before).containsExactly(live);
        }

        @Test
        void rejectedStartDoesNotConsumeStartSequence() {
            Match first = board.startMatch("Spain", "Brazil");

            assertThatThrownBy(() -> board.startMatch("Brazil", "Chile"))
                    .isInstanceOf(TeamAlreadyPlayingException.class);
            assertThatThrownBy(() -> board.startMatch("Chile", "CHILE"))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> board.startMatch("Chile", ""))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> board.startMatch("Chile", null))
                    .isInstanceOf(NullPointerException.class);
            Match second = board.startMatch("Chile", "Italy");

            assertThat(second.startSequence()).isEqualTo(first.startSequence() + 1);
        }
    }

    @Nested
    class Summary {

        // Returns live matches oldest first, so a summary that lacks the "most recently started
        // first" tie-break would come out in the wrong order every time, not by chance.
        private final InsertionOrderRepository repository = new InsertionOrderRepository();
        private final ScoreBoard board = new ScoreBoard(repository);

        private Match saveLive(String home, int homeScore, String away, int awayScore) {
            Match match = new Match(UUID.randomUUID(), home, away, homeScore, awayScore,
                    MatchStatus.LIVE, repository.nextStartSequence());
            repository.save(match);
            return match;
        }

        @Test
        void emptyBoardHasEmptySummary() {
            assertThat(board.getSummary()).isEmpty();
        }

        @Test
        void listsMostRecentlyStartedFirstWhenAllAreNilNil() {
            Match first = board.startMatch("Mexico", "Canada");
            Match second = board.startMatch("Spain", "Brazil");
            Match third = board.startMatch("Germany", "France");

            assertThat(board.getSummary()).containsExactly(third, second, first);
        }

        @Test
        void ordersByTotalScoreThenMostRecentlyStarted() {
            Match low = saveLive("Mexico", 0, "Canada", 1);
            Match highest = saveLive("Spain", 4, "Brazil", 3);
            Match oldestTie = saveLive("Germany", 2, "France", 2);
            Match middleTie = saveLive("Uruguay", 1, "Italy", 3);
            Match newestTie = saveLive("Portugal", 4, "Poland", 0);
            Match nil = saveLive("Argentina", 0, "Australia", 0);

            assertThat(board.getSummary())
                    .containsExactly(highest, newestTie, middleTie, oldestTie, low, nil);
        }

        @Test
        void excludesFinishedMatches() {
            Match live = saveLive("Mexico", 0, "Canada", 1);
            repository.save(saveLive("Spain", 4, "Brazil", 3).finish());

            assertThat(board.getSummary()).containsExactly(live);
        }

        @Test
        void returnedListCannotBeModified() {
            Match match = board.startMatch("Mexico", "Canada");
            List<Match> summary = board.getSummary();
            Match other = new Match(UUID.randomUUID(), "Spain", "Brazil", 0, 0,
                    MatchStatus.LIVE, Long.MAX_VALUE);

            assertThatThrownBy(() -> summary.add(other))
                    .isInstanceOf(UnsupportedOperationException.class);
            assertThatThrownBy(summary::clear)
                    .isInstanceOf(UnsupportedOperationException.class);

            assertThat(summary).containsExactly(match);
            assertThat(board.getSummary()).containsExactly(match);
        }

        @Test
        void returnedListIsSnapshotNotLiveView() {
            Match first = board.startMatch("Mexico", "Canada");
            List<Match> summary = board.getSummary();

            board.startMatch("Spain", "Brazil");

            assertThat(summary).containsExactly(first);
        }
    }
}
