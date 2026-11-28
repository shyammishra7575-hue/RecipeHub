package com.recipehub.favorite;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Set;

public interface FavoriteRepository extends JpaRepository<Favorite, FavoriteId> {

    @Query("select f.id.recipeId from Favorite f where f.id.userId = :userId and f.id.recipeId in :recipeIds")
    Set<Long> findFavoritedIds(@Param("userId") Long userId, @Param("recipeIds") Collection<Long> recipeIds);

    @Query(value = "select f from Favorite f join fetch f.recipe r join fetch r.author where f.id.userId = :userId and r.hidden = false order by f.createdAt desc",
            countQuery = "select count(f) from Favorite f where f.id.userId = :userId and f.recipe.hidden = false")
    Page<Favorite> findVisibleByUser(@Param("userId") Long userId, Pageable pageable);

    @Query("select f.id.recipeId from Favorite f where f.id.userId = :userId")
    List<Long> findAllRecipeIdsByUser(@Param("userId") Long userId);

    /** Idempotent insert: returns 1 when a row was created, 0 if it already existed. */
    @Modifying
    @Query(value = "INSERT INTO favorites (user_id, recipe_id) VALUES (:userId, :recipeId) ON CONFLICT DO NOTHING",
            nativeQuery = true)
    int insertIfAbsent(@Param("userId") Long userId, @Param("recipeId") Long recipeId);

    @Modifying
    @Query("delete from Favorite f where f.id.userId = :userId and f.id.recipeId = :recipeId")
    int deleteByUserAndRecipe(@Param("userId") Long userId, @Param("recipeId") Long recipeId);
}
