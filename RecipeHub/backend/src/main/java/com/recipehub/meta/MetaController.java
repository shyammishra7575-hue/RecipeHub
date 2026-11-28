package com.recipehub.meta;

import com.recipehub.common.Text;
import com.recipehub.recipe.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.persistence.EntityManager;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/v1/meta")
@Validated
@Tag(name = "Metadata")
public class MetaController {
    private final EntityManager em;
    private final IngredientRepository ingredients;

    public MetaController(EntityManager em, IngredientRepository ingredients) {
        this.em = em;
        this.ingredients = ingredients;
    }

    public record Options(List<String> cuisines, List<String> categories, List<String> difficulties,
                          List<String> dietaryTags, List<String> sortOptions) {}

    public record CategoryCount(String category, long count) {}

    @GetMapping("/options")
    @Operation(summary = "Allowed values for recipe enums")
    public Options options() {
        return new Options(names(Cuisine.values()), names(Category.values()), names(Difficulty.values()),
                names(DietaryTag.values()), names(RecipeDtos.SortOption.values()));
    }

    @GetMapping("/categories")
    @Operation(summary = "Published recipe counts per category (for the home page)")
    @Transactional(readOnly = true)
    public List<CategoryCount> categories() {
        List<Object[]> rows = em.createQuery("""
                select r.category, count(r) from Recipe r
                where r.status = com.recipehub.recipe.RecipeStatus.PUBLISHED and r.hidden = false
                group by r.category order by count(r) desc""", Object[].class).getResultList();
        return rows.stream().map(r -> new CategoryCount(((Category) r[0]).name(), (Long) r[1])).toList();
    }

    @GetMapping("/ingredients")
    @Operation(summary = "Ingredient name suggestions for autocomplete")
    @Transactional(readOnly = true)
    public List<String> ingredientSuggestions(@RequestParam @Size(min = 1, max = 40) String prefix) {
        String p = Text.normalizeName(prefix).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        return ingredients.suggest(p, PageRequest.of(0, 10));
    }

    private static List<String> names(Enum<?>[] values) {
        return Arrays.stream(values).map(Enum::name).toList();
    }
}
