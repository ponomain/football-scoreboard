package io.github.ponomain.scoreboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ScoreBoardTest {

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

        @ParameterizedTest
        @ValueSource(strings = {"\tSPAIN\n", "\u2003sPaIn\u3000"})
        void rejectsSameTeamPaddedWithOtherWhitespace(String spain) {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> board.startMatch("Spain", spain))
                    .withMessageContaining("itself");
        }

        @ParameterizedTest
        @ValueSource(strings = {"\tSPAIN\n", "\u2003sPaIn\u3000"})
        void rejectsLiveTeamPaddedWithOtherWhitespace(String spain) {
            Match live = board.startMatch("Spain", "Brazil");

            assertThatThrownBy(() -> board.startMatch(spain, "Chile"))
                    .isInstanceOf(TeamAlreadyPlayingException.class)
                    .hasMessageContaining(live.id().toString());
            assertThat(board.getSummary()).containsExactly(live);
        }

        @ParameterizedTest
        @ValueSource(strings = {"\u00A0", "\u2007", "\u202F"})
        void rejectsNameOfOnlyNoBreakSpace(String blank) {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> board.startMatch(blank, "Canada"))
                    .withMessageContaining("blank");
        }

        @ParameterizedTest
        @ValueSource(strings = {"\u00A0", "\u2007", "\u202F"})
        void rejectsLiveTeamPaddedWithNoBreakSpace(String space) {
            Match live = board.startMatch("Spain", "Brazil");

            assertThatThrownBy(() -> board.startMatch("Spain" + space, "Chile"))
                    .isInstanceOf(TeamAlreadyPlayingException.class)
                    .hasMessageContaining(live.id().toString());
            assertThat(board.getSummary()).containsExactly(live);
        }

        @Test
        void rejectsLiveTeamWrittenWithDecomposedCharacters() {
            Match live = board.startMatch("Curaçao", "Brazil");

            assertThatThrownBy(() -> board.startMatch("Curaçao", "Chile"))
                    .isInstanceOf(TeamAlreadyPlayingException.class)
                    .hasMessageContaining(live.id().toString());
            assertThat(board.getSummary()).containsExactly(live);
        }

        @Test
        void rejectedStartWithLiveAwayTeamLeavesHomeTeamFree() {
            Match live = board.startMatch("Spain", "Brazil");

            assertThatThrownBy(() -> board.startMatch("Chile", "Spain"))
                    .isInstanceOf(TeamAlreadyPlayingException.class);
            Match chile = board.startMatch("Chile", "Italy");

            assertThat(board.getSummary()).containsExactly(chile, live);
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

    @Nested
    class UpdateScore {

        private final InsertionOrderRepository repository = new InsertionOrderRepository();
        private final ScoreBoard board = new ScoreBoard(repository);

        @Test
        void setsAbsoluteScoresVisibleInSummary() {
            Match match = board.startMatch("Mexico", "Canada");

            board.updateScore(match.id(), 0, 2);
            Match updated = board.updateScore(match.id(), 1, 3);

            assertThat(updated.homeScore()).isEqualTo(1);
            assertThat(updated.awayScore()).isEqualTo(3);
            assertThat(board.getSummary()).containsExactly(updated);
        }

        @Test
        void acceptsLowerScore() {
            Match match = board.startMatch("Mexico", "Canada");
            board.updateScore(match.id(), 0, 1);

            Match corrected = board.updateScore(match.id(), 0, 0);

            assertThat(corrected.homeScore()).isZero();
            assertThat(corrected.awayScore()).isZero();
            assertThat(board.getSummary()).containsExactly(corrected);
        }

        @Test
        void sameUpdateTwiceGivesSameResult() {
            Match match = board.startMatch("Mexico", "Canada");

            Match first = board.updateScore(match.id(), 2, 1);
            Match second = board.updateScore(match.id(), 2, 1);

            assertThat(second).isEqualTo(first);
            assertThat(board.getSummary()).containsExactly(first);
        }

        @Test
        void keepsIdTeamsStatusAndStartSequence() {
            Match match = board.startMatch("Mexico", "Canada");

            Match updated = board.updateScore(match.id(), 3, 4);

            assertThat(updated).isEqualTo(new Match(match.id(), "Mexico", "Canada", 3, 4,
                    MatchStatus.LIVE, match.startSequence()));
            assertThat(repository.findById(match.id())).contains(updated);
        }

        @Test
        void updatedMatchKeepsItsTieBreakPosition() {
            Match oldest = board.startMatch("Mexico", "Canada");
            Match newest = board.startMatch("Spain", "Brazil");
            Match untouched = board.startMatch("Germany", "France");

            // Update the newer match first, so update order differs from start order.
            Match newestUpdated = board.updateScore(newest.id(), 1, 1);
            Match oldestUpdated = board.updateScore(oldest.id(), 2, 0);

            assertThat(board.getSummary()).containsExactly(newestUpdated, oldestUpdated, untouched);
        }

        @Test
        void updatingOneMatchDoesNotChangeAnother() {
            Match mexico = board.startMatch("Mexico", "Canada");
            Match spain = board.startMatch("Spain", "Brazil");
            Match spainUpdated = board.updateScore(spain.id(), 1, 0);

            board.updateScore(mexico.id(), 0, 5);

            assertThat(repository.findById(spain.id())).contains(spainUpdated);
        }

        @Test
        void listsMatchAtIntMaxScoresBeforeTenTen() {
            Match huge = board.startMatch("Mexico", "Canada");
            Match tenTen = board.startMatch("Spain", "Brazil");

            Match hugeUpdated = board.updateScore(huge.id(), Integer.MAX_VALUE, Integer.MAX_VALUE);
            Match tenTenUpdated = board.updateScore(tenTen.id(), 10, 10);

            assertThat(hugeUpdated.totalScore()).isEqualTo(2L * Integer.MAX_VALUE);
            assertThat(board.getSummary()).containsExactly(hugeUpdated, tenTenUpdated);
        }

        @ParameterizedTest
        @CsvSource({"-1, 0", "0, -1", "-1, -1", "-2147483648, 3"})
        void rejectsNegativeScoreAndKeepsStoredMatch(int homeScore, int awayScore) {
            Match match = board.startMatch("Mexico", "Canada");
            Match stored = board.updateScore(match.id(), 1, 2);

            assertThatIllegalArgumentException()
                    .isThrownBy(() -> board.updateScore(match.id(), homeScore, awayScore))
                    .withMessageContaining("negative");

            assertThat(repository.findById(match.id())).contains(stored);
            assertThat(board.getSummary()).containsExactly(stored);
        }

        @Test
        void validatesScoresBeforeLookingUpTheMatch() {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> board.updateScore(UUID.randomUUID(), -1, 0));
        }

        @Test
        void rejectsNullId() {
            assertThatNullPointerException()
                    .isThrownBy(() -> board.updateScore(null, 1, 0))
                    .withMessageContaining("id");
        }

        @Test
        void rejectsUnknownId() {
            board.startMatch("Mexico", "Canada");
            UUID unknown = UUID.randomUUID();

            assertThatThrownBy(() -> board.updateScore(unknown, 1, 0))
                    .isInstanceOf(MatchNotFoundException.class)
                    .hasMessageContaining(unknown.toString());
        }

        @Test
        void rejectsFinishedMatchAndKeepsIt() {
            Match match = board.startMatch("Spain", "Brazil");
            board.updateScore(match.id(), 1, 0);
            Match finished = board.finishMatch(match.id());

            assertThatThrownBy(() -> board.updateScore(match.id(), 2, 0))
                    .isInstanceOf(MatchNotLiveException.class)
                    .hasMessageContaining(match.id().toString());

            assertThat(repository.findById(match.id())).contains(finished);
        }
    }

    @Nested
    class FinishMatch {

        private final InMemoryMatchRepository repository = new InMemoryMatchRepository();
        private final ScoreBoard board = new ScoreBoard(repository);

        @Test
        void finishedMatchLeavesSummaryAndKeepsItsScore() {
            Match mexico = board.startMatch("Mexico", "Canada");
            Match spain = board.startMatch("Spain", "Brazil");
            board.updateScore(spain.id(), 2, 1);

            Match finished = board.finishMatch(spain.id());

            assertThat(finished).isEqualTo(new Match(spain.id(), "Spain", "Brazil", 2, 1,
                    MatchStatus.FINISHED, spain.startSequence()));
            assertThat(board.getSummary()).containsExactly(mexico);
        }

        @Test
        void finishedMatchStaysInRepositoryAsFinished() {
            Match match = board.startMatch("Spain", "Brazil");

            Match finished = board.finishMatch(match.id());

            assertThat(repository.findById(match.id())).contains(finished);
            assertThat(finished.status()).isEqualTo(MatchStatus.FINISHED);
        }

        @Test
        void rejectsFinishingTwiceAndKeepsStoredMatch() {
            Match match = board.startMatch("Spain", "Brazil");
            Match finished = board.finishMatch(match.id());

            assertThatThrownBy(() -> board.finishMatch(match.id()))
                    .isInstanceOf(MatchNotLiveException.class)
                    .hasMessageContaining(match.id().toString());

            assertThat(repository.findById(match.id())).contains(finished);
        }

        @Test
        void rejectsUnknownId() {
            Match live = board.startMatch("Mexico", "Canada");
            UUID unknown = UUID.randomUUID();

            assertThatThrownBy(() -> board.finishMatch(unknown))
                    .isInstanceOf(MatchNotFoundException.class)
                    .hasMessageContaining(unknown.toString());

            assertThat(board.getSummary()).containsExactly(live);
        }

        @Test
        void rejectsNullId() {
            assertThatNullPointerException()
                    .isThrownBy(() -> board.finishMatch(null))
                    .withMessageContaining("id");
        }

        @Test
        void teamsOfFinishedMatchCanStartNewMatches() {
            Match spain = board.startMatch("Spain", "Brazil");
            board.finishMatch(spain.id());

            Match spainItaly = board.startMatch("Spain", "Italy");
            Match chileBrazil = board.startMatch("Chile", "Brazil");

            assertThat(board.getSummary()).containsExactly(chileBrazil, spainItaly);
            assertThat(spainItaly.id()).isNotEqualTo(spain.id());
            assertThat(spainItaly.startSequence()).isGreaterThan(spain.startSequence());
        }
    }
}
