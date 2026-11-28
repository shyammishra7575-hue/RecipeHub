package com.recipehub.favorite;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class FavoriteId implements Serializable {
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "recipe_id")
    private Long recipeId;

    protected FavoriteId() {}

    public FavoriteId(Long userId, Long recipeId) {
        this.userId = userId;
        this.recipeId = recipeId;
    }

    public Long getUserId() { return userId; }

    public Long getRecipeId() { return recipeId; }

    @Override
    public boolean equals(Object o) {
        return o instanceof FavoriteId f && Objects.equals(userId, f.userId) && Objects.equals(recipeId, f.recipeId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, recipeId);
    }
}
