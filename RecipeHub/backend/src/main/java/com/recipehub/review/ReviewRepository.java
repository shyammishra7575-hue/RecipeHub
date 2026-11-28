package com.recipehub.review;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ReviewRepository extends JpaRepository<Review, Long> {
    @EntityGraph(attributePaths = "user")
    Page<Review> findByRecipeIdOrderByCreatedAtDesc(Long recipeId, Pageable pageable);

    Optional<Review> findByRecipeIdAndUserId(Long recipeId, Long userId);

    boolean existsByRecipeIdAndUserId(Long recipeId, Long userId);

    @Query("select r.rating, count(r) from Review r where r.recipe.id = :recipeId group by r.rating")
    List<Object[]> ratingHistogram(@Param("recipeId") Long recipeId);
}
