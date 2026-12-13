package io.github.ponomain.scoreboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.Locale;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class TeamNamesTest {

    private final Locale originalLocale = Locale.getDefault();

    @AfterEach
    void restoreDefaultLocale() {
        Locale.setDefault(originalLocale);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            " Costa\u00A0Rica ",
            "\r\nCosta\u00A0Rica\t\u000B",
            "\u2003Costa\u00A0Rica\u3000",
            "\u00A0Costa\u00A0Rica\u2007\u202F"})
    void displayNameTrimsSurroundingWhitespaceAndKeepsInnerSpacesAndCase(String padded) {
        assertThat(TeamNames.displayName(padded)).isEqualTo("Costa\u00A0Rica");
    }

    @Test
    void displayNameComposesCharactersToNfc() {
        assertThat(TeamNames.displayName("Curac\u0327ao")).isEqualTo("Cura\u00E7ao");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " \t\n", "\u2003\u3000", "\u00A0", "\u2007", "\u202F"})
    void blankNameIsRejected(String blank) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> TeamNames.displayName(blank))
                .withMessageContaining("blank");
        assertThatIllegalArgumentException().isThrownBy(() -> TeamNames.key(blank));
    }

    @ParameterizedTest
    @CsvSource({"' SPAIN ', spain", "ITALY, italy", "CURAC\u0327AO, cura\u00E7ao"})
    void keyIsLowerCasedIndependentlyOfTheDefaultLocale(String name, String key) {
        Locale.setDefault(Locale.forLanguageTag("tr-TR"));

        assertThat(TeamNames.key(name)).isEqualTo(key);
    }
}
