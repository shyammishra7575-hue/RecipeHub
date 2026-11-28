package com.recipehub.favorite;

import com.recipehub.recipe.Recipe;
import com.recipehub.user.User;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/** A saved recipe. The composite primary key makes duplicate favorites impossible. */
@Entity
@Table(name = "favorites")
@Getter
@NoArgsConstructor
public class Favorite {
    @EmbeddedId
    private FavoriteId id;

    @MapsId("userId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @MapsId("recipeId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recipe_id")
    private Recipe recipe;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Favorite(User user, Recipe recipe) {
        this.id = new FavoriteId(user.getId(), recipe.getId());
        this.user = user;
        this.recipe = recipe;
    }
}
