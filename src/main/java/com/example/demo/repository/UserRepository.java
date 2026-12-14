package com.example.demo.repository;

import com.example.demo.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Integer> {
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);

    default Optional<User> findByUsername(String username) {
        return findByEmail(username);
    }

    default boolean existsByUsername(String username) {
        return existsByEmail(username);
    }
}
