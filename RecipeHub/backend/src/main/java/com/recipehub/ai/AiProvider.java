package com.recipehub.ai;

import com.recipehub.ai.AiDtos.*;

import java.util.List;

/**
 * A large-language-model backend. Implementations must return validated structured data or throw
 * {@link AiUnavailableException}; they must never invent a response when the provider fails.
 */
public interface AiProvider {
    String name();

    String model();

    /** @param favoriteTitles titles of the user's saved recipes (personalised mode only, may be empty) */
    List<Suggestion> suggest(SuggestRequest request, List<String> favoriteTitles);

    List<Substitution> substitutions(SubstitutionRequest request);
}
