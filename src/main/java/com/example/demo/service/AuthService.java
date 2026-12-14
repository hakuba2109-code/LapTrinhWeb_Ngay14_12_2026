package com.example.demo.service;

import com.example.demo.dto.AuthResponse;
import com.example.demo.model.Token;
import com.example.demo.model.User;
import com.example.demo.repository.UserRepository;
import com.example.demo.security.NimbusJwtService;
import com.nimbusds.jwt.SignedJWT;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final NimbusJwtService jwtService;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public AuthResponse login(String username, String password) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("Invalid credentials"));

        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new RuntimeException("Invalid credentials");
        }

        jwtService.revokeAllUserTokens(username);

        String accessToken = jwtService.generateAccessToken(user);
        String refreshToken = jwtService.generateRefreshToken(user);

        return new AuthResponse(accessToken, refreshToken,
                Instant.now().plusMillis(jwtService.getAccessTokenExpiration()),
                Instant.now().plusMillis(jwtService.getRefreshTokenExpiration()));
    }

    @Transactional
    public AuthResponse refresh(String refreshToken) {
        if (!jwtService.validateToken(refreshToken)) {
            throw new RuntimeException("Invalid refresh token");
        }

        Optional<String> usernameOpt = jwtService.getUsernameFromToken(refreshToken);
        if (usernameOpt.isEmpty()) {
            throw new RuntimeException("Cannot extract username from refresh token");
        }

        String username = usernameOpt.get();

        try {
            String tokenId = SignedJWT.parse(refreshToken).getJWTClaimsSet().getJWTID();
            Optional<Token> tokenOpt = jwtService.getTokenById(tokenId);

            if (tokenOpt.isEmpty() || tokenOpt.get().isRevoked() || tokenOpt.get().isExpired()) {
                throw new RuntimeException("Refresh token revoked or expired");
            }
        } catch (Exception e) {
            throw new RuntimeException("Invalid refresh token format", e);
        }

        jwtService.revokeAllRefreshTokens(username);

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found"));

        String newAccessToken = jwtService.generateAccessToken(user);
        String newRefreshToken = jwtService.generateRefreshToken(user);

        return new AuthResponse(newAccessToken, newRefreshToken,
                Instant.now().plusMillis(jwtService.getAccessTokenExpiration()),
                Instant.now().plusMillis(jwtService.getRefreshTokenExpiration()));
    }

    @Transactional
    public void logout(String tokenValue) {
        jwtService.revokeToken(tokenValue);
    }

    @Transactional
    public void logoutAll(String username) {
        jwtService.revokeAllUserTokens(username);
    }

    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));

        return org.springframework.security.core.userdetails.User
                .withUsername(user.getUsername())
                .password(user.getPassword())
                .roles(user.getRole())
                .accountExpired(false)
                .accountLocked(false)
                .credentialsExpired(false)
                .build();
    }
}
