package io.github.ponomain.scoreboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class InMemoryMatchRepositoryTest {

    private final InMemoryMatchRepository repository = new InMemoryMatchRepository();

    private static Match live(String home, String away, long startSequence) {
        return new Match(UUID.randomUUID(), home, away, 0, 0, MatchStatus.LIVE, startSequence);
    }

    @Test
    void nextStartSequenceStartsAtOneAndIncreasesByOne() {
        assertThat(repository.nextStartSequence()).isEqualTo(1L);
        assertThat(repository.nextStartSequence()).isEqualTo(2L);
        assertThat(repository.nextStartSequence()).isEqualTo(3L);
    }

    @Test
    void findByIdReturnsSavedMatch() {
        Match match = live("Mexico", "Canada", 1L);

        repository.save(match);

        assertThat(repository.findById(match.id())).contains(match);
    }

    @Test
    void saveWithSameIdReplacesMatch() {
        Match original = live("Mexico", "Canada", 1L);
        Match updated = original.withScore(0, 5);

        repository.save(original);
        repository.save(updated);

        assertThat(repository.findById(original.id())).contains(updated);
        assertThat(repository.findLive()).containsExactly(updated);
    }

    @Test
    void findByIdOfUnknownIdIsEmpty() {
        repository.save(live("Mexico", "Canada", 1L));

        assertThat(repository.findById(UUID.randomUUID())).isEmpty();
    }

    @Test
    void findLiveReturnsOnlyLiveMatches() {
        Match liveMatch = live("Mexico", "Canada", 1L);
        Match finishedMatch = live("Spain", "Brazil", 2L).finish();

        repository.save(liveMatch);
        repository.save(finishedMatch);

        assertThat(repository.findLive()).containsExactly(liveMatch);
    }

    @Test
    void findLiveReturnsEveryLiveMatch() {
        Match first = live("Mexico", "Canada", 1L);
        Match second = live("Spain", "Brazil", 2L);
        Match finishedMatch = live("Germany", "France", 3L).finish();

        repository.save(first);
        repository.save(second);
        repository.save(finishedMatch);

        assertThat(repository.findLive()).containsExactlyInAnyOrder(first, second);
    }

    @Test
    void findLiveIsEmptyWhenNothingSaved() {
        assertThat(repository.findLive()).isEmpty();
    }

    @Test
    void findLiveReturnsUnmodifiableSnapshot() {
        Match liveMatch = live("Mexico", "Canada", 1L);
        repository.save(liveMatch);

        List<Match> snapshot = repository.findLive();
        repository.save(liveMatch.finish());

        assertThat(snapshot).containsExactly(liveMatch);
        assertThatThrownBy(() -> snapshot.add(live("Spain", "Brazil", 2L)))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void findByTeamReturnsHomeAndAwayLiveAndFinished() {
        Match first = live("Mexico", "Canada", 1L).finish();
        Match second = live("Brazil", "Mexico", 2L).finish();
        Match third = live("Mexico", "Spain", 3L);
        repository.save(second);
        repository.save(third);
        repository.save(first);

        assertThat(repository.findByTeam("mexico")).containsExactlyInAnyOrder(first, second, third);
    }

    @Test
    void findByTeamSkipsOtherTeamsMatches() {
        Match mexico = live("Mexico", "Canada", 1L);
        repository.save(mexico);
        repository.save(live("Spain", "Brazil", 2L));
        repository.save(live("Germany", "France", 3L).finish());

        assertThat(repository.findByTeam("canada")).containsExactly(mexico);
    }

    @Test
    void findByTeamOfUnknownKeyIsEmpty() {
        repository.save(live("Mexico", "Canada", 1L));

        assertThat(repository.findByTeam("italy")).isEmpty();
    }

    @Test
    void findByTeamReturnsUnmodifiableSnapshot() {
        Match mexico = live("Mexico", "Canada", 1L);
        repository.save(mexico);

        List<Match> snapshot = repository.findByTeam("mexico");
        repository.save(live("Mexico", "Spain", 2L));

        assertThat(snapshot).containsExactly(mexico);
        assertThatThrownBy(() -> snapshot.add(live("Spain", "Brazil", 3L)))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void findByTeamRejectsNull() {
        assertThatNullPointerException()
                .isThrownBy(() -> repository.findByTeam(null))
                .withMessageContaining("teamKey");
    }

    @Test
    void saveRejectsNull() {
        assertThatNullPointerException()
                .isThrownBy(() -> repository.save(null))
                .withMessageContaining("match");
    }

    @Test
    void findByIdRejectsNull() {
        assertThatNullPointerException()
                .isThrownBy(() -> repository.findById(null))
                .withMessageContaining("id");
    }
}
