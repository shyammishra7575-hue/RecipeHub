package com.recipehub.user;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    @Query("select u from User u where (:q is null or lower(u.email) like :q escape '\\' or lower(u.displayName) like :q escape '\\')")
    Page<User> search(@Param("q") String q, Pageable pageable);

    long countByRole(Role role);
}
