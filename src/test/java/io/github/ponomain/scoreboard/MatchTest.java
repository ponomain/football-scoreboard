package io.github.ponomain.scoreboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MatchTest {

    private static final UUID ID = UUID.randomUUID();

    @Test
    void storesTrimmedTeamNames() {
        Match match = new Match(ID, " Mexico ", "\u00A0Canada\t", 0, 5, MatchStatus.LIVE, 1L);

        assertThat(match).hasToString("Mexico 0 - Canada 5");
    }

    @ParameterizedTest
    @CsvSource({"-1, 0", "0, -1"})
    void rejectsNegativeScore(int homeScore, int awayScore) {
        assertThatIllegalArgumentException().isThrownBy(() ->
                new Match(ID, "Mexico", "Canada", homeScore, awayScore, MatchStatus.LIVE, 1L));
    }
}
