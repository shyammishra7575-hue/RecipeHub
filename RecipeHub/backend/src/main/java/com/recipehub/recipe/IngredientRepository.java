package com.recipehub.recipe;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface IngredientRepository extends JpaRepository<Ingredient, Long> {
    Optional<Ingredient> findByName(String name);

    /** Race-safe insert: concurrent creators of the same ingredient both succeed. */
    @Modifying
    @Query(value = "INSERT INTO ingredients (name) VALUES (:name) ON CONFLICT (name) DO NOTHING", nativeQuery = true)
    void insertIfAbsent(@Param("name") String name);

    @Query("select i.name from Ingredient i where i.name like :prefix escape '\\' order by i.name")
    List<String> suggest(@Param("prefix") String prefix, org.springframework.data.domain.Pageable pageable);
}
