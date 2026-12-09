package io.github.ponomain.scoreboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TeamHistoryTest {

    private final ScoreBoard board = new ScoreBoard();

    @Test
    void historyHasHomeAndAwayLiveAndFinishedNewestFirst() {
        Match first = board.finishMatch(board.startMatch("Mexico", "Canada").id());
        Match second = board.finishMatch(board.startMatch("Brazil", "Mexico").id());
        Match third = board.startMatch("Mexico", "Spain");

        assertThat(board.findMatchesByTeam("Mexico")).containsExactly(third, second, first);
    }

    @Test
    void boardOrdersHistoryWhateverOrderTheRepositoryReturns() {
        ScoreBoard oldestFirst = new ScoreBoard(new InsertionOrderRepository());
        Match first = oldestFirst.finishMatch(oldestFirst.startMatch("Mexico", "Canada").id());
        Match second = oldestFirst.startMatch("Mexico", "Spain");

        assertThat(oldestFirst.findMatchesByTeam("Mexico")).containsExactly(second, first);
    }

    @Test
    void historySkipsOtherTeamsMatches() {
        Match mexico = board.startMatch("Mexico", "Canada");
        board.startMatch("Spain", "Brazil");

        assertThat(board.findMatchesByTeam("Canada")).containsExactly(mexico);
    }

    @ParameterizedTest
    @ValueSource(strings = {" MEXICO ", "mexico", "\u00A0Mexico\u00A0"})
    void teamIsMatchedByKey(String team) {
        Match match = board.startMatch("Mexico", "Canada");

        assertThat(board.findMatchesByTeam(team)).containsExactly(match);
    }

    @Test
    void unknownTeamHasEmptyHistory() {
        board.startMatch("Mexico", "Canada");

        assertThat(board.findMatchesByTeam("Italy")).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "\u00A0"})
    void blankTeamIsRejected(String team) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> board.findMatchesByTeam(team))
                .withMessageContaining("blank");
    }

    @Test
    void nullTeamIsRejected() {
        assertThatNullPointerException()
                .isThrownBy(() -> board.findMatchesByTeam(null))
                .withMessageContaining("team name");
    }

    @Test
    void teamThatPlayedTwiceHasTwoEntriesNewestFirst() {
        Match first = board.finishMatch(board.startMatch("Mexico", "Canada").id());
        Match second = board.startMatch("Canada", "Mexico");

        assertThat(board.findMatchesByTeam("Mexico")).containsExactly(second, first);
    }

    @Test
    void historyIsUnmodifiable() {
        Match match = board.startMatch("Mexico", "Canada");

        List<Match> history = board.findMatchesByTeam("Mexico");

        assertThatThrownBy(() -> history.add(match))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void laterUpdateShowsInFreshCall() {
        Match match = board.startMatch("Mexico", "Canada");

        Match updated = board.updateScore(match.id(), 0, 5);

        assertThat(board.findMatchesByTeam("Mexico")).containsExactly(updated);
        assertThat(updated).isNotEqualTo(match);
    }
}
