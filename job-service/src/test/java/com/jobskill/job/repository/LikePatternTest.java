package com.jobskill.job.repository;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LikePatternTest {

    @Test
    void plainTextIsLowerCasedAndWrappedInWildcards() {
        assertThat(LikePattern.containsIgnoreCase("Backend Dev")).isEqualTo("%backend dev%");
    }

    @Test
    void likeWildcardsTypedByTheUserAreEscaped() {
        assertThat(LikePattern.containsIgnoreCase("100%")).isEqualTo("%100!%%");
        assertThat(LikePattern.containsIgnoreCase("c_sharp")).isEqualTo("%c!_sharp%");
    }

    @Test
    void theEscapeCharacterItselfIsEscaped() {
        assertThat(LikePattern.containsIgnoreCase("wow!")).isEqualTo("%wow!!%");
        assertThat(LikePattern.containsIgnoreCase("!%_")).isEqualTo("%!!!%!_%");
    }

    @Test
    void charactersWithNoMeaningInLikeAreLeftAlone() {
        assertThat(LikePattern.containsIgnoreCase("c# / .net \\ 'x'")).isEqualTo("%c# / .net \\ 'x'%");
    }
}
