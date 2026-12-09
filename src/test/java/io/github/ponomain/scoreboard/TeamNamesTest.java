package io.github.ponomain.scoreboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Locale;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class TeamNamesTest {

    private final Locale originalLocale = Locale.getDefault();

    @AfterEach
    void restoreDefaultLocale() {
        Locale.setDefault(originalLocale);
    }

    @Test
    void keyIsTrimmedAndLowerCased() {
        assertThat(TeamNames.key(" Spain ")).isEqualTo("spain");
    }

    @Test
    void displayNameIsTrimmedAndKeepsCase() {
        assertThat(TeamNames.displayName(" Spain ")).isEqualTo("Spain");
    }

    @Test
    void keyRejectsEmptyName() {
        assertThatThrownBy(() -> TeamNames.key("")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void keyRejectsBlankName() {
        assertThatThrownBy(() -> TeamNames.key("   ")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void displayNameRejectsBlankName() {
        assertThatThrownBy(() -> TeamNames.displayName("  "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void keyRejectsNull() {
        assertThatNullPointerException().isThrownBy(() -> TeamNames.key(null));
    }

    @Test
    void displayNameRejectsNull() {
        assertThatNullPointerException().isThrownBy(() -> TeamNames.displayName(null));
    }

    @Test
    void keyDoesNotDependOnDefaultLocale() {
        Locale.setDefault(Locale.forLanguageTag("tr-TR"));

        assertThat(TeamNames.key("ITALY")).isEqualTo(TeamNames.key("italy"));
    }
}
