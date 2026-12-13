package io.github.ponomain.scoreboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class InMemoryMatchRepositoryTest {

    private final InMemoryMatchRepository repository = new InMemoryMatchRepository();

    private Match saveLive(String home, String away) {
        Match match = new Match(UUID.randomUUID(), home, away, 0, 0, MatchStatus.LIVE,
                repository.nextStartSequence());
        repository.save(match);
        return match;
    }

    private Match saveFinished(String home, String away) {
        Match match = saveLive(home, away).finish();
        repository.save(match);
        return match;
    }

    @Test
    void nextStartSequenceStartsAtOneAndIncreasesByOne() {
        assertThat(List.of(repository.nextStartSequence(), repository.nextStartSequence()))
                .containsExactly(1L, 2L);
    }

    @Test
    void saveInsertsOrReplacesById() {
        Match original = saveLive("Mexico", "Canada");
        Match updated = original.withScore(0, 5);

        repository.save(updated);

        assertThat(repository.findById(original.id())).contains(updated);
        assertThat(repository.findById(UUID.randomUUID())).isEmpty();
        assertThat(repository.findLive()).containsExactly(updated);
    }

    @Test
    void findLiveReturnsOnlyLiveMatches() {
        Match mexico = saveLive("Mexico", "Canada");
        Match spain = saveLive("Spain", "Brazil");
        saveFinished("Germany", "France");

        assertThat(repository.findLive()).containsExactlyInAnyOrder(mexico, spain);
    }

    @Test
    void findByTeamReturnsHomeAndAwayMatchesLiveAndFinished() {
        Match home = saveFinished("Mexico", "Canada");
        Match away = saveFinished("Brazil", "Mexico");
        Match live = saveLive("Mexico", "Spain");
        saveLive("Germany", "France");

        assertThat(repository.findByTeam("mexico")).containsExactlyInAnyOrder(home, away, live);
    }

    @Test
    void returnedListsAreUnmodifiableSnapshots() {
        Match mexico = saveLive("Mexico", "Canada");
        List<Match> live = repository.findLive();
        List<Match> byTeam = repository.findByTeam("mexico");

        repository.save(mexico.finish());

        assertThat(live).containsExactly(mexico);
        assertThat(byTeam).containsExactly(mexico);
        assertThatThrownBy(live::clear).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(byTeam::clear).isInstanceOf(UnsupportedOperationException.class);
    }
}
