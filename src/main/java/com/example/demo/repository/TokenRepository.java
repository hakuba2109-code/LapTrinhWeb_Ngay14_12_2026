package com.example.demo.repository;

import com.example.demo.model.Token;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface TokenRepository extends JpaRepository<Token, Long> {
    Optional<Token> findByTokenId(String tokenId);
    Optional<Token> findByTokenValue(String tokenValue);
    List<Token> findByUsernameAndRevokedFalse(String username);
    List<Token> findByUsername(String username);
    void deleteByExpiryDateBefore(Instant instant);
    
    @Query("DELETE FROM Token t WHERE t.expiryDate < :now AND t.revoked = true")
    void deleteExpiredRevokedTokens(@Param("now") Instant now);
}
