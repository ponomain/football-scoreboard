package io.github.ponomain.scoreboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Locale;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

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

    @ParameterizedTest
    @ValueSource(strings = {"\tSpain\n", "\r\nSpain\u000B", "\u2003Spain\u3000"})
    void displayNameStripsAnyWhitespace(String padded) {
        assertThat(TeamNames.displayName(padded)).isEqualTo("Spain");
    }

    @ParameterizedTest
    @ValueSource(strings = {"\u2003", "\u3000\n", "\u000B\f"})
    void keyRejectsNameOfOtherWhitespace(String blank) {
        assertThatThrownBy(() -> TeamNames.key(blank)).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"\u00A0", "\u2007", "\u202F"})
    void displayNameStripsNoBreakSpacesAtEdgesAndKeepsInnerOnes(String space) {
        assertThat(TeamNames.displayName(space + "Costa" + space + "Rica" + space))
                .isEqualTo("Costa" + space + "Rica");
    }

    @ParameterizedTest
    @ValueSource(strings = {"\u00A0", "\u2007", "\u202F", " \u00A0\t\u202F\n\u2007"})
    void keyRejectsNameOfNoBreakSpaces(String blank) {
        assertThatThrownBy(() -> TeamNames.key(blank)).isInstanceOf(IllegalArgumentException.class);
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
    void displayNameComposesCharactersToNfc() {
        assertThat(TeamNames.displayName("Curaçao")).isEqualTo("Curaçao");
    }

    @Test
    void keyTreatsComposedAndDecomposedFormsAsOneName() {
        assertThat(TeamNames.key("Curaçao")).isEqualTo(TeamNames.key("CURAÇAO"));
    }

    @Test
    void keyDoesNotDependOnDefaultLocale() {
        Locale.setDefault(Locale.forLanguageTag("tr-TR"));

        assertThat(TeamNames.key("ITALY")).isEqualTo(TeamNames.key("italy"));
    }
}
