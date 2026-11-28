package com.recipehub.ai;

import com.recipehub.ai.AiDtos.Substitution;
import com.recipehub.common.Text;
import com.recipehub.recipe.DietaryTag;

import java.util.*;

/**
 * Deterministic, hand-written table of common kitchen substitutions used when AI is disabled.
 * Each entry lists the dietary tags the substitute is compatible with.
 */
final class SubstitutionCatalog {
    private record Entry(Substitution sub, Set<DietaryTag> fits) {}

    private static final Set<DietaryTag> VEGAN_SET = EnumSet.of(DietaryTag.VEGAN, DietaryTag.VEGETARIAN,
            DietaryTag.DAIRY_FREE);
    private static final Map<String, List<Entry>> TABLE = new LinkedHashMap<>();

    static {
        add("butter", "Olive oil", "1 cup butter = 3/4 cup olive oil", "Best for savoury cooking; not for frosting.", VEGAN_SET);
        add("butter", "Coconut oil", "1:1", "Solid when cool so it works in baking; adds slight coconut flavour.", VEGAN_SET);
        add("butter", "Unsweetened applesauce", "1 cup butter = 1/2 cup applesauce", "For cakes and muffins; makes them denser and less rich.", VEGAN_SET);
        add("egg", "Flax egg", "1 egg = 1 tbsp ground flaxseed + 3 tbsp water, rested 5 min", "Binds well in baking; slightly nutty.", VEGAN_SET);
        add("egg", "Mashed banana", "1 egg = 1/4 cup mashed ripe banana", "Adds sweetness and moisture; good in pancakes and quick breads.", VEGAN_SET);
        add("egg", "Aquafaba", "1 egg = 3 tbsp chickpea cooking liquid", "Whips like egg white for meringues and mousses.", VEGAN_SET);
        add("milk", "Oat milk", "1:1", "Neutral flavour, works in most recipes.", VEGAN_SET);
        add("milk", "Soy milk", "1:1", "Highest protein of plant milks; good for sauces.", EnumSet.of(DietaryTag.VEGAN, DietaryTag.VEGETARIAN, DietaryTag.DAIRY_FREE, DietaryTag.NUT_FREE));
        add("buttermilk", "Milk + lemon juice", "1 cup = 1 cup milk + 1 tbsp lemon juice, rested 5 min", "Gives the same acidity for baking.", EnumSet.of(DietaryTag.VEGETARIAN));
        add("heavy cream", "Coconut cream", "1:1", "Rich and thick; adds coconut flavour.", VEGAN_SET);
        add("heavy cream", "Milk + butter", "1 cup = 3/4 cup milk + 1/4 cup melted butter", "For cooking, not for whipping.", EnumSet.of(DietaryTag.VEGETARIAN));
        add("sour cream", "Greek yogurt", "1:1", "Tangier and lighter; stir in off the heat to avoid splitting.", EnumSet.of(DietaryTag.VEGETARIAN, DietaryTag.HIGH_PROTEIN));
        add("yogurt", "Sour cream", "1:1", "Richer; similar tang.", EnumSet.of(DietaryTag.VEGETARIAN));
        add("parmesan", "Nutritional yeast", "1/4 cup parmesan = 3 tbsp nutritional yeast", "Savoury, cheesy flavour without dairy.", VEGAN_SET);
        add("cheese", "Nutritional yeast", "to taste", "Gives a cheesy flavour; does not melt.", VEGAN_SET);
        add("all-purpose flour", "Gluten-free flour blend", "1:1 (add 1/4 tsp xanthan gum per cup if the blend has none)", "Check the label for certified gluten-free.", EnumSet.of(DietaryTag.GLUTEN_FREE, DietaryTag.VEGAN, DietaryTag.VEGETARIAN));
        add("flour", "Almond flour", "1 cup = 1 cup almond flour plus an extra egg for structure", "Low-carb but contains tree nuts.", EnumSet.of(DietaryTag.GLUTEN_FREE, DietaryTag.LOW_CARB, DietaryTag.KETO));
        add("breadcrumbs", "Rolled oats", "1:1, pulsed briefly", "Use certified gluten-free oats if needed.", EnumSet.of(DietaryTag.VEGAN, DietaryTag.VEGETARIAN));
        add("breadcrumbs", "Crushed cornflakes", "1:1", "Extra crunchy coating.", EnumSet.of(DietaryTag.VEGAN, DietaryTag.VEGETARIAN));
        add("sugar", "Honey", "1 cup sugar = 3/4 cup honey; reduce other liquid by 1/4 cup", "Browns faster; lower oven by 15°C.", EnumSet.of(DietaryTag.VEGETARIAN, DietaryTag.DAIRY_FREE));
        add("sugar", "Maple syrup", "1 cup sugar = 3/4 cup maple syrup; reduce liquid by 3 tbsp", "Adds caramel notes.", VEGAN_SET);
        add("brown sugar", "White sugar + molasses", "1 cup = 1 cup sugar + 1 tbsp molasses", "Same flavour and moisture.", VEGAN_SET);
        add("soy sauce", "Tamari", "1:1", "Usually gluten-free; check the label.", EnumSet.of(DietaryTag.GLUTEN_FREE, DietaryTag.VEGAN, DietaryTag.VEGETARIAN));
        add("soy sauce", "Coconut aminos", "1:1, add a pinch of salt", "Soy-free and slightly sweeter.", EnumSet.of(DietaryTag.GLUTEN_FREE, DietaryTag.VEGAN, DietaryTag.VEGETARIAN));
        add("rice", "Cauliflower rice", "1:1 by volume", "Much lower in carbohydrates; cook only 5 minutes.", EnumSet.of(DietaryTag.LOW_CARB, DietaryTag.KETO, DietaryTag.VEGAN, DietaryTag.VEGETARIAN, DietaryTag.GLUTEN_FREE));
        add("pasta", "Zucchini noodles", "1 medium zucchini per serving", "Low-carb; salt and drain to avoid watery sauce.", EnumSet.of(DietaryTag.LOW_CARB, DietaryTag.KETO, DietaryTag.VEGAN, DietaryTag.VEGETARIAN, DietaryTag.GLUTEN_FREE));
        add("pasta", "Gluten-free pasta", "1:1", "Cook a minute less and rinse to prevent stickiness.", EnumSet.of(DietaryTag.GLUTEN_FREE, DietaryTag.VEGAN, DietaryTag.VEGETARIAN));
        add("chicken", "Firm tofu", "1:1 by weight, pressed", "Absorbs marinades well.", EnumSet.of(DietaryTag.VEGAN, DietaryTag.VEGETARIAN, DietaryTag.HIGH_PROTEIN, DietaryTag.DAIRY_FREE));
        add("chicken", "Chickpeas", "1 cup cooked per 150 g chicken", "Good in curries and stews.", EnumSet.of(DietaryTag.VEGAN, DietaryTag.VEGETARIAN, DietaryTag.DAIRY_FREE));
        add("ground beef", "Brown lentils", "1 cup cooked per 150 g beef", "Great in bolognese and tacos.", EnumSet.of(DietaryTag.VEGAN, DietaryTag.VEGETARIAN, DietaryTag.DAIRY_FREE));
        add("beef", "Mushrooms", "1:1 by weight", "Meaty texture and umami.", EnumSet.of(DietaryTag.VEGAN, DietaryTag.VEGETARIAN, DietaryTag.LOW_CARB));
        add("bacon", "Smoked tempeh", "1:1", "Smoky and crisp when pan-fried.", EnumSet.of(DietaryTag.VEGAN, DietaryTag.VEGETARIAN, DietaryTag.HALAL));
        add("fish sauce", "Soy sauce + lime", "1 tbsp = 1 tbsp soy sauce + squeeze of lime", "Salty umami without fish.", EnumSet.of(DietaryTag.VEGAN, DietaryTag.VEGETARIAN));
        add("wine", "Stock + vinegar", "1 cup = 1 cup stock + 1 tbsp wine vinegar", "Alcohol-free.", EnumSet.of(DietaryTag.HALAL));
        add("white wine", "Stock + lemon juice", "1 cup = 1 cup stock + 1 tbsp lemon juice", "Alcohol-free.", EnumSet.of(DietaryTag.HALAL));
        add("lemon juice", "Lime juice", "1:1", "Slightly more floral.", VEGAN_SET);
        add("lemon juice", "White wine vinegar", "1 tbsp = 1/2 tbsp vinegar", "Sharper; use less.", VEGAN_SET);
        add("garlic", "Garlic powder", "1 clove = 1/8 tsp", "Milder; add with liquids.", VEGAN_SET);
        add("onion", "Onion powder", "1 medium onion = 1 tbsp", "No texture; flavour only.", VEGAN_SET);
        add("fresh herbs", "Dried herbs", "1 tbsp fresh = 1 tsp dried", "Add earlier in cooking.", VEGAN_SET);
        add("cornstarch", "All-purpose flour", "1 tbsp cornstarch = 2 tbsp flour", "Cook 2 extra minutes to remove raw taste. Not gluten-free.", EnumSet.of(DietaryTag.VEGAN, DietaryTag.VEGETARIAN));
        add("baking powder", "Baking soda + cream of tartar", "1 tsp = 1/4 tsp soda + 1/2 tsp cream of tartar", "Use immediately.", VEGAN_SET);
        add("peanut butter", "Sunflower seed butter", "1:1", "Nut-free; may turn green when baked with soda (harmless).", EnumSet.of(DietaryTag.NUT_FREE, DietaryTag.VEGAN, DietaryTag.VEGETARIAN));
        add("pine nuts", "Sunflower seeds", "1:1, toasted", "Nut-free alternative for pesto.", EnumSet.of(DietaryTag.NUT_FREE, DietaryTag.VEGAN, DietaryTag.VEGETARIAN));
        add("mayonnaise", "Greek yogurt", "1:1", "Lighter and tangier.", EnumSet.of(DietaryTag.VEGETARIAN, DietaryTag.HIGH_PROTEIN));
        add("tortilla", "Large lettuce leaves", "1 leaf per tortilla", "Low-carb wrap.", EnumSet.of(DietaryTag.LOW_CARB, DietaryTag.KETO, DietaryTag.VEGAN, DietaryTag.GLUTEN_FREE));
        add("potato", "Cauliflower", "1:1 by weight", "Lower-carb mash; steam well and blend.", EnumSet.of(DietaryTag.LOW_CARB, DietaryTag.KETO, DietaryTag.VEGAN));
        add("chicken stock", "Vegetable stock", "1:1", "Lighter flavour; add a splash of soy for depth.", VEGAN_SET);
    }

    private static void add(String key, String substitute, String ratio, String notes, Set<DietaryTag> fits) {
        TABLE.computeIfAbsent(key, k -> new ArrayList<>()).add(new Entry(new Substitution(substitute, ratio, notes), fits));
    }

    /**
     * Finds substitutes whose key matches the ingredient (exact, otherwise contained-in), filtered so every
     * requested dietary tag is satisfied.
     */
    static List<Substitution> lookup(String ingredient, Set<DietaryTag> required) {
        String q = RuleBasedAssistant.stem(Text.normalizeName(ingredient));
        List<Entry> exact = new ArrayList<>();
        List<Entry> partial = new ArrayList<>();
        for (Map.Entry<String, List<Entry>> e : TABLE.entrySet()) {
            String key = RuleBasedAssistant.stem(e.getKey());
            if (q.equals(key)) exact.addAll(e.getValue());
            else if (q.contains(key) || key.contains(q)) partial.addAll(e.getValue());
        }
        // An exact entry ("butter") wins over loosely related ones ("peanut butter").
        List<Entry> matches = exact.isEmpty() ? partial : exact;
        Set<DietaryTag> need = required == null ? Set.of() : required;
        return matches.stream().filter(m -> m.fits().containsAll(need)).map(Entry::sub).distinct().limit(6).toList();
    }
}
