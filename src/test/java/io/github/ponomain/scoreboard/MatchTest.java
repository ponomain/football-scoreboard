package io.github.ponomain.scoreboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class MatchTest {

    private static final UUID ID = UUID.randomUUID();

    private static Match live(String home, String away, int homeScore, int awayScore) {
        return new Match(ID, home, away, homeScore, awayScore, MatchStatus.LIVE, 7L);
    }

    @Test
    void totalScoreIsSumOfBothScores() {
        assertThat(live("Mexico", "Canada", 0, 5).totalScore()).isEqualTo(5L);
    }

    @Test
    void totalScoreDoesNotOverflowInt() {
        Match match = live("Mexico", "Canada", Integer.MAX_VALUE, Integer.MAX_VALUE);

        assertThat(match.totalScore()).isEqualTo(4294967294L);
    }

    @Test
    void rejectsNegativeHomeScore() {
        assertThatThrownBy(() -> live("Mexico", "Canada", -1, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("-1");
    }

    @Test
    void rejectsNegativeAwayScore() {
        assertThatThrownBy(() -> live("Mexico", "Canada", 0, -2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("-2");
    }

    @Test
    void rejectsBlankTeamName() {
        assertThatThrownBy(() -> live("  ", "Canada", 0, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> live("Mexico", "", 0, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void storesTrimmedTeamNames() {
        Match match = live(" Mexico ", " Canada ", 0, 0);

        assertThat(match.homeTeam()).isEqualTo("Mexico");
        assertThat(match.awayTeam()).isEqualTo("Canada");
    }

    @Test
    void rejectsNullId() {
        assertThatNullPointerException()
                .isThrownBy(() -> new Match(null, "Mexico", "Canada", 0, 0, MatchStatus.LIVE, 1L));
    }

    @Test
    void rejectsNullHomeTeam() {
        assertThatNullPointerException()
                .isThrownBy(() -> new Match(ID, null, "Canada", 0, 0, MatchStatus.LIVE, 1L));
    }

    @Test
    void rejectsNullAwayTeam() {
        assertThatNullPointerException()
                .isThrownBy(() -> new Match(ID, "Mexico", null, 0, 0, MatchStatus.LIVE, 1L));
    }

    @Test
    void rejectsNullStatus() {
        assertThatNullPointerException()
                .isThrownBy(() -> new Match(ID, "Mexico", "Canada", 0, 0, null, 1L));
    }

    @Test
    void withScoreReturnsNewMatchWithOnlyScoresChanged() {
        Match original = live("Mexico", "Canada", 0, 0);

        Match updated = original.withScore(1, 2);

        assertThat(updated).isEqualTo(
                new Match(ID, "Mexico", "Canada", 1, 2, MatchStatus.LIVE, 7L));
        assertThat(original.homeScore()).isZero();
        assertThat(original.awayScore()).isZero();
    }

    @Test
    void withScoreRejectsNegativeScore() {
        Match original = live("Mexico", "Canada", 0, 0);

        assertThatThrownBy(() -> original.withScore(0, -1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void finishMarksMatchFinishedAndKeepsOtherFields() {
        Match original = live("Mexico", "Canada", 0, 5);

        Match finished = original.finish();

        assertThat(finished.status()).isEqualTo(MatchStatus.FINISHED);
        assertThat(finished).isEqualTo(
                new Match(ID, "Mexico", "Canada", 0, 5, MatchStatus.FINISHED, 7L));
        assertThat(original.status()).isEqualTo(MatchStatus.LIVE);
    }

    @Test
    void isLiveReflectsStatus() {
        Match match = live("Mexico", "Canada", 0, 0);

        assertThat(match.isLive()).isTrue();
        assertThat(match.finish().isLive()).isFalse();
    }

    @Test
    void involvesMatchesEitherTeamByKey() {
        Match match = live("Mexico", "Canada", 0, 0);

        assertThat(match.involves("canada")).isTrue();
        assertThat(match.involves("mexico")).isTrue();
    }

    @Test
    void involvesIsFalseForOtherTeam() {
        assertThat(live("Mexico", "Canada", 0, 0).involves("brazil")).isFalse();
    }

    @Test
    void involvesRejectsNullKey() {
        Match match = live("Mexico", "Canada", 0, 0);

        assertThatNullPointerException().isThrownBy(() -> match.involves(null));
    }

    @Test
    void toStringShowsTeamsAndScores() {
        assertThat(live("Mexico", "Canada", 0, 5)).hasToString("Mexico 0 - Canada 5");
    }
}
