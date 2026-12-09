package io.github.ponomain.scoreboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class ExceptionsTest {

    private static final UUID MATCH_ID = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");
    private static final Match MATCH =
            new Match(MATCH_ID, "Mexico", "Canada", 0, 5, MatchStatus.FINISHED, 1L);
    private static final Match LIVE_MATCH =
            new Match(MATCH_ID, "Mexico", "Canada", 0, 5, MatchStatus.LIVE, 1L);

    @Test
    void scoreBoardExceptionIsUnchecked() {
        assertThat(RuntimeException.class).isAssignableFrom(ScoreBoardException.class);
    }

    @Test
    void matchNotFoundNamesTheId() {
        MatchNotFoundException exception = new MatchNotFoundException(MATCH_ID);

        assertThat(exception)
                .isInstanceOf(ScoreBoardException.class)
                .hasMessageContaining(MATCH_ID.toString());
    }

    @Test
    void matchNotFoundRejectsNullId() {
        assertThatNullPointerException().isThrownBy(() -> new MatchNotFoundException(null));
    }

    @Test
    void matchNotLiveNamesTheMatch() {
        MatchNotLiveException exception = new MatchNotLiveException(MATCH);

        assertThat(exception)
                .isInstanceOf(ScoreBoardException.class)
                .hasMessageContaining(MATCH.toString())
                .hasMessageContaining(MATCH_ID.toString());
    }

    @Test
    void teamAlreadyPlayingNamesTheTeamAndTheMatch() {
        TeamAlreadyPlayingException exception = new TeamAlreadyPlayingException("Mexico", LIVE_MATCH);

        assertThat(exception)
                .isInstanceOf(ScoreBoardException.class)
                .hasMessageContaining("Mexico")
                .hasMessageContaining(LIVE_MATCH.toString())
                .hasMessageContaining(MATCH_ID.toString());
    }
}
