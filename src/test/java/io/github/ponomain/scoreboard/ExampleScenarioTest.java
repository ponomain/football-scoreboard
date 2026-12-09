package io.github.ponomain.scoreboard;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** The example scenario of the task statement, through the public API only. */
class ExampleScenarioTest {

    @Test
    void summaryOfTheTaskExampleIsInTheExpectedOrder() {
        ScoreBoard board = new ScoreBoard();

        Match mexico = board.startMatch("Mexico", "Canada");
        Match spain = board.startMatch("Spain", "Brazil");
        Match germany = board.startMatch("Germany", "France");
        Match uruguay = board.startMatch("Uruguay", "Italy");
        Match argentina = board.startMatch("Argentina", "Australia");

        board.updateScore(mexico.id(), 0, 5);
        board.updateScore(spain.id(), 10, 2);
        board.updateScore(germany.id(), 2, 2);
        board.updateScore(uruguay.id(), 6, 6);
        board.updateScore(argentina.id(), 3, 1);

        assertThat(board.getSummary())
                .extracting(Match::toString)
                .containsExactly(
                        "Uruguay 6 - Italy 6",
                        "Spain 10 - Brazil 2",
                        "Mexico 0 - Canada 5",
                        "Argentina 3 - Australia 1",
                        "Germany 2 - France 2");
    }
}
