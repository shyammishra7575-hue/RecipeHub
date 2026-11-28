package com.recipehub.recipe;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RecipeRepository extends JpaRepository<Recipe, Long>, JpaSpecificationExecutor<Recipe> {
    Optional<Recipe> findBySlug(String slug);

    boolean existsBySlug(String slug);

    Page<Recipe> findByAuthorId(Long authorId, Pageable pageable);

    @Query("select count(r) from Recipe r where r.author.id = :authorId and r.status = com.recipehub.recipe.RecipeStatus.PUBLISHED and r.hidden = false")
    long countPublicByAuthor(@Param("authorId") Long authorId);

    @Query("""
            select r from Recipe r where r.status = com.recipehub.recipe.RecipeStatus.PUBLISHED and r.hidden = false
              and r.id <> :id and (r.cuisine = :cuisine or r.category = :category)
            order by case when r.cuisine = :cuisine and r.category = :category then 0 else 1 end,
                     r.avgRating desc, r.reviewCount desc, r.id desc""")
    List<Recipe> findRelated(@Param("id") Long id, @Param("cuisine") Cuisine cuisine,
                             @Param("category") Category category, Pageable pageable);

    /** Recalculates the cached rating aggregates from the real review rows. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            UPDATE recipes SET
              avg_rating = COALESCE((SELECT ROUND(AVG(rating)::numeric, 2) FROM reviews WHERE recipe_id = :id), 0),
              review_count = (SELECT COUNT(*) FROM reviews WHERE recipe_id = :id)
            WHERE id = :id""", nativeQuery = true)
    void refreshRatingStats(@Param("id") Long id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "UPDATE recipes SET favorite_count = (SELECT COUNT(*) FROM favorites WHERE recipe_id = :id) WHERE id = :id",
            nativeQuery = true)
    void refreshFavoriteCount(@Param("id") Long id);

    @Modifying
    @Query(value = "UPDATE recipes SET view_count = view_count + 1 WHERE id = :id", nativeQuery = true)
    void incrementViews(@Param("id") Long id);

    /** Published recipes that use at least one ingredient whose name contains one of the given terms. */
    @Query(value = """
            SELECT DISTINCT r.id FROM recipes r
              JOIN recipe_ingredients ri ON ri.recipe_id = r.id
              JOIN ingredients i ON i.id = ri.ingredient_id
            WHERE r.status = 'PUBLISHED' AND r.hidden = FALSE AND i.name LIKE ANY (CAST(:patterns AS text[]))
            LIMIT 300""", nativeQuery = true)
    List<Long> findIdsUsingAnyIngredient(@Param("patterns") String[] patterns);

    @Query("select r from Recipe r where r.id in :ids")
    List<Recipe> findAllByIdIn(@Param("ids") Collection<Long> ids);

    long countByStatusAndHidden(RecipeStatus status, boolean hidden);

    long countByHidden(boolean hidden);
}
