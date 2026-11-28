package com.recipehub.ai;

import com.recipehub.ai.AiDtos.*;
import com.recipehub.common.ApiException;
import com.recipehub.common.Text;
import com.recipehub.recipe.*;
import com.recipehub.recipe.RecipeDtos.RecipeSummary;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

/**
 * Deterministic fallback assistant (AI_ENABLED=false or user choice). It does not generate text: it
 * ranks real published recipes by ingredient overlap and applies the same filters as search.
 */
@Component
public class RuleBasedAssistant {
    /** Common pantry items that are not counted as "missing". */
    static final Set<String> PANTRY = Set.of("salt", "black pepper", "pepper", "water", "olive oil", "vegetable oil",
            "oil", "sugar", "sea salt", "kosher salt");

    private final RecipeRepository recipes;
    private final RecipeService recipeService;

    public RuleBasedAssistant(RecipeRepository recipes, RecipeService recipeService) {
        this.recipes = recipes;
        this.recipeService = recipeService;
    }

    @Transactional(readOnly = true)
    public List<Suggestion> suggest(SuggestRequest req) {
        if (req.mode() == Mode.PERSONALIZED) {
            return personalized(req);
        }
        List<String> terms = normalizedTerms(req.ingredients());
        if (terms.isEmpty()) {
            throw ApiException.badRequest("Enter at least one ingredient");
        }
        String[] patterns = terms.stream().map(t -> Text.likeContains(stem(t))).toArray(String[]::new);
        List<Long> ids = recipes.findIdsUsingAnyIngredient(patterns);
        if (ids.isEmpty()) return List.of();

        record Scored(Recipe recipe, List<String> matched, List<String> missing, int termsUsed, double score) {}
        List<Scored> scored = new ArrayList<>();
        for (Recipe r : recipes.findAllByIdIn(ids)) {
            if (!passesFilters(r, req)) continue;
            List<String> names = r.getIngredients().stream().map(i -> i.getIngredient().getName()).toList();
            List<String> matched = new ArrayList<>();
            List<String> missing = new ArrayList<>();
            Set<String> usedTerms = new HashSet<>();
            for (String name : names) {
                Optional<String> hit = terms.stream().filter(t -> matches(name, t)).findFirst();
                if (hit.isPresent()) {
                    matched.add(name);
                    usedTerms.add(hit.get());
                } else if (!PANTRY.contains(name)) {
                    missing.add(name);
                }
            }
            if (matched.isEmpty()) continue;
            int counted = matched.size() + missing.size();
            double coverage = counted == 0 ? 0 : (double) matched.size() / counted;
            double usage = (double) usedTerms.size() / terms.size();
            // Leftover mode favours recipes that use up more of what you have; ingredient mode favours
            // recipes you can make with the fewest extra purchases.
            double score = req.mode() == Mode.LEFTOVERS ? 0.65 * usage + 0.35 * coverage : 0.7 * coverage + 0.3 * usage;
            scored.add(new Scored(r, matched, missing, usedTerms.size(), Math.round(score * 100) / 100.0));
        }
        return scored.stream()
                .sorted(Comparator.comparingDouble(Scored::score).reversed()
                        .thenComparing(s -> s.recipe().getAvgRating(), Comparator.reverseOrder())
                        .thenComparing(s -> s.recipe().getId()))
                .limit(6)
                .map(s -> toSuggestion(s.recipe(), s.matched(), s.missing(), s.score()))
                .toList();
    }

    private List<Suggestion> personalized(SuggestRequest req) {
        RecipeService.RecommendationResponse rec = recipeService.recommendations(24);
        List<Long> ids = rec.recipes().stream().map(RecipeSummary::id).toList();
        Map<Long, Recipe> byId = new HashMap<>();
        recipes.findAllByIdIn(ids).forEach(r -> byId.put(r.getId(), r));
        return ids.stream().map(byId::get).filter(Objects::nonNull).filter(r -> passesFilters(r, req)).limit(6)
                .map(r -> toSuggestion(r, List.of(), List.of(), null)).toList();
    }

    public List<Substitution> substitutions(SubstitutionRequest req) {
        return SubstitutionCatalog.lookup(req.ingredient(), req.dietaryTags());
    }

    static boolean passesFilters(Recipe r, SuggestRequest req) {
        if (req.dietaryTags() != null && !r.getDietaryTags().containsAll(req.dietaryTags())) return false;
        if (req.maxMinutes() != null && r.computedTotalMinutes() > req.maxMinutes()) return false;
        if (req.cuisine() != null && r.getCuisine() != req.cuisine()) return false;
        return req.difficulty() == null || r.getDifficulty() == req.difficulty();
    }

    private static Suggestion toSuggestion(Recipe r, List<String> matched, List<String> missing, Double score) {
        return new Suggestion(r.getTitle(), r.getDescription(), r.getCuisine(), r.getCategory(), r.getDifficulty(),
                r.getPrepMinutes(), r.getCookMinutes(), r.getServings(), EnumSet.copyOf(withNone(r.getDietaryTags())),
                r.getIngredients().stream().map(i -> new SuggestedIngredient(i.getIngredient().getName(),
                        i.getQuantity() == null ? null : i.getQuantity().stripTrailingZeros(), i.getUnit())).toList(),
                r.getInstructions().stream().map(RecipeInstruction::getText).toList(),
                matched, missing, r.getId(), r.getSlug(), r.getImageUrl(), score);
    }

    private static Collection<DietaryTag> withNone(Set<DietaryTag> tags) {
        return tags.isEmpty() ? EnumSet.noneOf(DietaryTag.class) : tags;
    }

    static List<String> normalizedTerms(List<String> raw) {
        if (raw == null) return List.of();
        return raw.stream().map(Text::normalizeName).filter(s -> s != null && s.length() >= 2).distinct().limit(25).toList();
    }

    /** Word-aware match: "tomatoes" matches "cherry tomato", "egg" matches "eggs" but not "eggplant". */
    static boolean matches(String ingredientName, String term) {
        String t = stem(term);
        for (String word : ingredientName.split("[^a-z0-9]+")) {
            if (stem(word).equals(t)) return true;
        }
        return stem(ingredientName).equals(t) || (t.contains(" ") && ingredientName.contains(t));
    }

    /** Very small English plural stemmer, sufficient for ingredient names. */
    static String stem(String w) {
        if (w == null) return "";
        String s = w.trim();
        if (s.endsWith("oes") && s.length() > 4) return s.substring(0, s.length() - 2);
        if (s.endsWith("ies") && s.length() > 4) return s.substring(0, s.length() - 3) + "y";
        if (s.endsWith("ches") || s.endsWith("shes")) return s.substring(0, s.length() - 2);
        if (s.endsWith("s") && !s.endsWith("ss") && s.length() > 3) return s.substring(0, s.length() - 1);
        return s;
    }

    static BigDecimal nz(BigDecimal b) {
        return b == null ? BigDecimal.ZERO : b;
    }
}
