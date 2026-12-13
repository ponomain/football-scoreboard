package io.github.ponomain.scoreboard;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TeamHistoryTest {

    private final ScoreBoard board = new ScoreBoard(new InsertionOrderRepository());

    @Test
    void historyHasLiveAndFinishedMatchesNewestFirstAndMatchesTheNameByKey() {
        Match first = board.finishMatch(board.startMatch("Mexico", "Canada").id());
        Match second = board.finishMatch(board.startMatch("Brazil", "Mexico").id());
        Match third = board.startMatch("Mexico", "Spain");

        assertThat(board.findMatchesByTeam(" MEXICO ")).containsExactly(third, second, first);
    }

    @Test
    void teamWithoutMatchesHasEmptyHistory() {
        board.startMatch("Mexico", "Canada");

        assertThat(board.findMatchesByTeam("Italy")).isEmpty();
    }
}
