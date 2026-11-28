package com.recipehub.comment;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CommentRepository extends JpaRepository<Comment, Long> {
    @EntityGraph(attributePaths = "user")
    @Query("select c from Comment c where c.recipe.id = :recipeId and (c.hidden = false or :includeHidden = true) order by c.createdAt desc")
    Page<Comment> findForRecipe(@Param("recipeId") Long recipeId, @Param("includeHidden") boolean includeHidden,
                                Pageable pageable);

    long countByHidden(boolean hidden);
}
