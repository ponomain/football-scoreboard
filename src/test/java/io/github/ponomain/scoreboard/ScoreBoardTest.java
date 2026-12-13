package io.github.ponomain.scoreboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

class ScoreBoardTest {

    private static final String SPAIN_LIVE =
            " is already playing in a live match: Spain 0 - Brazil 0";

    private final InsertionOrderRepository repository = new InsertionOrderRepository();
    private final ScoreBoard board = new ScoreBoard(repository);

    private Match start(String home, String away, int homeScore, int awayScore) {
        return board.updateScore(board.startMatch(home, away).id(), homeScore, awayScore);
    }

    @Test
    void startedMatchIsLiveAtNilNilAndInTheSummary() {
        Match match = board.startMatch("Mexico", "Canada");

        assertThat(match).isEqualTo(
                new Match(match.id(), "Mexico", "Canada", 0, 0, MatchStatus.LIVE, 1L));
        assertThat(board.getSummary()).containsExactly(match);
    }

    @Test
    void nullArgumentsAreRejected() {
        List<ThrowingCallable> calls = List.of(
                () -> new ScoreBoard(null),
                () -> board.startMatch(null, "Canada"),
                () -> board.startMatch("Mexico", null),
                () -> board.updateScore(null, 1, 0),
                () -> board.finishMatch(null),
                () -> board.findMatchesByTeam(null));

        calls.forEach(call -> assertThatNullPointerException().isThrownBy(call));
    }

    static Stream<Arguments> rejectedStarts() {
        Class<TeamAlreadyPlayingException> playing = TeamAlreadyPlayingException.class;
        return Stream.of(
                arguments("Spain", " spain ", IllegalArgumentException.class, "cannot play itself"),
                arguments("spain", "Peru", playing, "'spain'" + SPAIN_LIVE),
                arguments("Brazil", "Peru", playing, "'Brazil'" + SPAIN_LIVE),
                arguments("Peru", "SPAIN", playing, "'SPAIN'" + SPAIN_LIVE),
                arguments("Chile", "Spain", playing,
                        "'Chile' is already playing in a live match: Italy 0 - Chile 0"));
    }

    @ParameterizedTest
    @MethodSource("rejectedStarts")
    void rejectedStartCreatesNoMatch(
            String home, String away, Class<? extends Exception> type, String message) {
        Match spain = board.startMatch("Spain", "Brazil");
        Match italy = board.startMatch("Italy", "Chile");

        assertThatThrownBy(() -> board.startMatch(home, away))
                .isInstanceOf(type)
                .hasMessageContaining(message);

        assertThat(board.getSummary()).containsExactly(italy, spain);
        assertThat(board.startMatch("Peru", "Mali").startSequence()).isEqualTo(3L);
    }

    @Test
    void teamsOfAFinishedMatchCanStartNewMatches() {
        board.finishMatch(board.startMatch("Spain", "Brazil").id());

        Match spainItaly = board.startMatch("Spain", "Italy");
        Match chileBrazil = board.startMatch("Chile", "Brazil");

        assertThat(board.getSummary()).containsExactly(chileBrazil, spainItaly);
    }

    @Test
    void updateSetsAbsoluteScoresAndKeepsTheRestOfTheMatch() {
        Match match = start("Mexico", "Canada", 3, 1);

        board.updateScore(match.id(), 2, 1);
        Match repeated = board.updateScore(match.id(), 2, 1);

        assertThat(repeated).isEqualTo(new Match(match.id(), "Mexico", "Canada", 2, 1,
                MatchStatus.LIVE, match.startSequence()));
        assertThat(board.getSummary()).containsExactly(repeated);
    }

    @ParameterizedTest
    @CsvSource({"-1, 0", "0, -1"})
    void negativeScoreIsRejectedBeforeTheMatchIsLookedUp(int homeScore, int awayScore) {
        Match stored = start("Mexico", "Canada", 1, 2);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> board.updateScore(stored.id(), homeScore, awayScore));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> board.updateScore(UUID.randomUUID(), homeScore, awayScore));
        assertThat(repository.findById(stored.id())).contains(stored);
    }

    @Test
    void unknownIdIsRejected() {
        UUID unknown = UUID.randomUUID();

        assertThatThrownBy(() -> board.updateScore(unknown, 1, 0))
                .isInstanceOf(MatchNotFoundException.class)
                .hasMessageContaining(unknown.toString());
        assertThatThrownBy(() -> board.finishMatch(unknown))
                .isInstanceOf(MatchNotFoundException.class)
                .hasMessageContaining(unknown.toString());
    }

    @Test
    void finishedMatchKeepsItsScoreAndLeavesTheSummary() {
        Match mexico = board.startMatch("Mexico", "Canada");
        Match spain = start("Spain", "Brazil", 2, 1);

        Match finished = board.finishMatch(spain.id());

        assertThat(finished).isEqualTo(new Match(spain.id(), "Spain", "Brazil", 2, 1,
                MatchStatus.FINISHED, spain.startSequence()));
        assertThat(repository.findById(spain.id())).contains(finished);
        assertThat(board.getSummary()).containsExactly(mexico);
    }

    @Test
    void finishedMatchCannotBeUpdatedOrFinishedAgain() {
        Match finished = board.finishMatch(board.startMatch("Spain", "Brazil").id());

        assertThatThrownBy(() -> board.updateScore(finished.id(), 1, 0))
                .isInstanceOf(MatchNotLiveException.class)
                .hasMessageContaining(finished.id().toString());
        assertThatThrownBy(() -> board.finishMatch(finished.id()))
                .isInstanceOf(MatchNotLiveException.class)
                .hasMessageContaining(finished.id().toString());
        assertThat(repository.findById(finished.id())).contains(finished);
    }

    @Test
    void emptyBoardHasEmptySummary() {
        assertThat(board.getSummary()).isEmpty();
    }

    // The repository lists matches oldest first, so a missing or reversed tie-break fails.
    @Test
    void summaryOrdersByTotalScoreThenMostRecentlyStarted() {
        Match low = start("Mexico", "Canada", 0, 1);
        Match oldestTie = start("Germany", "France", 2, 2);
        Match highest = start("Spain", "Brazil", 4, 3);
        Match newestTie = start("Uruguay", "Italy", 1, 3);
        Match nil = board.startMatch("Argentina", "Australia");

        assertThat(board.getSummary()).containsExactly(highest, newestTie, oldestTie, low, nil);
    }

    @Test
    void scoresAtTheIntLimitDoNotOverflowTheTotal() {
        Match huge = start("Mexico", "Canada", Integer.MAX_VALUE, Integer.MAX_VALUE);
        Match tenTen = start("Spain", "Brazil", 10, 10);

        assertThat(huge.totalScore()).isEqualTo(2L * Integer.MAX_VALUE);
        assertThat(board.getSummary()).containsExactly(huge, tenTen);
    }

    @Test
    void returnedListsCannotBeModified() {
        Match match = board.startMatch("Mexico", "Canada");

        assertThatThrownBy(() -> board.getSummary().clear())
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> board.findMatchesByTeam("Mexico").clear())
                .isInstanceOf(UnsupportedOperationException.class);
        assertThat(board.getSummary()).containsExactly(match);
    }
}
