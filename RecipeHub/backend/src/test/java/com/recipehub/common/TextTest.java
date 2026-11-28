package com.recipehub.common;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TextTest {
    @Test
    void slugifyProducesUrlSafeSlugs() {
        assertThat(Text.slugify("Crème Brûlée — Easy!")).isEqualTo("creme-brulee-easy");
        assertThat(Text.slugify("!!!")).isEqualTo("recipe");
        assertThat(Text.slugify("a".repeat(300))).hasSizeLessThanOrEqualTo(140);
    }

    @Test
    void cleanStripsControlCharactersAndCollapsesSpaces() {
        assertThat(Text.clean("  Hello\u0000   world \u0007 ")).isEqualTo("Hello world");
        assertThat(Text.clean("line1\nline2")).isEqualTo("line1\nline2");
        assertThat(Text.cleanToNull("   ")).isNull();
        assertThat(Text.normalizeName("  Red   ONION ")).isEqualTo("red onion");
    }

    @Test
    void likeContainsEscapesWildcards() {
        assertThat(Text.likeContains("50%_off\\")).isEqualTo("%50\\%\\_off\\\\%");
    }
}
