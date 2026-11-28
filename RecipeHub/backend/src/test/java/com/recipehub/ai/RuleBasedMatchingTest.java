package com.recipehub.ai;

import com.recipehub.recipe.DietaryTag;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class RuleBasedMatchingTest {
    @Test
    void stemmerHandlesCommonPlurals() {
        assertThat(RuleBasedAssistant.stem("tomatoes")).isEqualTo("tomato");
        assertThat(RuleBasedAssistant.stem("berries")).isEqualTo("berry");
        assertThat(RuleBasedAssistant.stem("eggs")).isEqualTo("egg");
        assertThat(RuleBasedAssistant.stem("peaches")).isEqualTo("peach");
        assertThat(RuleBasedAssistant.stem("glass")).isEqualTo("glass");
    }

    @Test
    void matchingIsWordAware() {
        assertThat(RuleBasedAssistant.matches("cherry tomatoes", "tomato")).isTrue();
        assertThat(RuleBasedAssistant.matches("eggs", "egg")).isTrue();
        assertThat(RuleBasedAssistant.matches("eggplant", "egg")).isFalse();
        assertThat(RuleBasedAssistant.matches("red onion", "red onion")).isTrue();
        assertThat(RuleBasedAssistant.matches("spring onion", "onions")).isTrue();
    }

    @Test
    void substitutionCatalogPrefersExactEntriesAndRespectsDiet() {
        assertThat(SubstitutionCatalog.lookup("Butter", Set.of()))
                .extracting(AiDtos.Substitution::substitute).doesNotContain("Sunflower seed butter").contains("Olive oil");
        assertThat(SubstitutionCatalog.lookup("heavy cream", Set.of(DietaryTag.VEGAN)))
                .extracting(AiDtos.Substitution::substitute).containsExactly("Coconut cream");
        assertThat(SubstitutionCatalog.lookup("unsalted butter", Set.of())).isNotEmpty();
        assertThat(SubstitutionCatalog.lookup("dragonfruit", Set.of())).isEmpty();
    }
}
