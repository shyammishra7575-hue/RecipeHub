package com.recipehub.recipe;

import com.recipehub.common.Auditable;
import com.recipehub.user.User;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "recipes")
@Getter
@Setter
@NoArgsConstructor
public class Recipe extends Auditable {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 160, updatable = false)
    private String slug;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(nullable = false, length = 2000)
    private String description;

    @Column(name = "image_url", length = 500)
    private String imageUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Cuisine cuisine;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Category category;

    @Column(name = "prep_minutes", nullable = false)
    private int prepMinutes;

    @Column(name = "cook_minutes", nullable = false)
    private int cookMinutes;

    /** Computed by PostgreSQL (GENERATED ALWAYS AS prep + cook). */
    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    @Column(name = "total_minutes", insertable = false, updatable = false)
    private Integer totalMinutes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Difficulty difficulty;

    @Column(nullable = false)
    private int servings;

    private Integer calories;

    @Column(name = "protein_g", precision = 7, scale = 1)
    private BigDecimal proteinG;

    @Column(name = "carbs_g", precision = 7, scale = 1)
    private BigDecimal carbsG;

    @Column(name = "fat_g", precision = 7, scale = 1)
    private BigDecimal fatG;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private RecipeStatus status = RecipeStatus.DRAFT;

    @Column(nullable = false)
    private boolean hidden;

    @Column(name = "hidden_reason", length = 300)
    private String hiddenReason;

    @Column(name = "ai_generated", nullable = false)
    private boolean aiGenerated;

    @Column(name = "avg_rating", nullable = false, precision = 3, scale = 2)
    private BigDecimal avgRating = BigDecimal.ZERO;

    @Column(name = "review_count", nullable = false)
    private int reviewCount;

    @Column(name = "favorite_count", nullable = false)
    private int favoriteCount;

    @Column(name = "view_count", nullable = false)
    private long viewCount;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id")
    private User author;

    @Column(name = "published_at")
    private Instant publishedAt;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "recipe_dietary_tags", joinColumns = @JoinColumn(name = "recipe_id"))
    @Column(name = "tag", length = 20)
    @Enumerated(EnumType.STRING)
    private Set<DietaryTag> dietaryTags = EnumSet.noneOf(DietaryTag.class);

    @OneToMany(mappedBy = "recipe", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<RecipeIngredient> ingredients = new ArrayList<>();

    @OneToMany(mappedBy = "recipe", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("stepNumber ASC")
    private List<RecipeInstruction> instructions = new ArrayList<>();

    public boolean isPubliclyVisible() {
        return status == RecipeStatus.PUBLISHED && !hidden;
    }

    public int computedTotalMinutes() {
        return totalMinutes != null ? totalMinutes : prepMinutes + cookMinutes;
    }
}
