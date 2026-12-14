package com.example.demo.security;

import com.example.demo.model.Token;
import com.example.demo.model.User;
import com.example.demo.repository.TokenRepository;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

@Service
public class NimbusJwtService {

    private final TokenRepository tokenRepository;
    private final String secret;
    private final long accessTokenExpiration;
    private final long refreshTokenExpiration;

    public NimbusJwtService(TokenRepository tokenRepository,
                            @Value("${jwt.secret}") String secret,
                            @Value("${jwt.expiration}") long accessTokenExpiration,
                            @Value("${jwt.refresh-token.expiration}") long refreshTokenExpiration) {
        this.tokenRepository = tokenRepository;
        this.secret = secret;
        this.accessTokenExpiration = accessTokenExpiration;
        this.refreshTokenExpiration = refreshTokenExpiration;
    }

    private MACSigner getSigner() throws JOSEException {
        return new MACSigner(secret.getBytes(StandardCharsets.UTF_8));
    }

    private MACVerifier getVerifier() throws JOSEException {
        return new MACVerifier(secret.getBytes(StandardCharsets.UTF_8));
    }

    @Transactional
    public String generateAccessToken(User user) {
        String tokenId = UUID.randomUUID().toString();
        Instant now = Instant.now();
        Instant expiry = now.plusMillis(accessTokenExpiration);

        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(user.getUsername())
                .jwtID(tokenId)
                .issueTime(Date.from(now))
                .expirationTime(Date.from(expiry))
                .issuer("demo-app")
                .claim("roles", user.getRole())
                .claim("type", "access_token")
                .build();

        JWSObject jwt = new JWSObject(
                new JWSHeader(JWSAlgorithm.HS256),
                new Payload(claims.toJSONObject())
        );

        try {
            jwt.sign(getSigner());
        } catch (JOSEException e) {
            throw new RuntimeException("Failed to sign access token", e);
        }

        String tokenValue = jwt.serialize();

        Token token = Token.builder()
                .tokenId(tokenId)
                .tokenValue(tokenValue)
                .tokenType(Token.TokenType.ACCESS_TOKEN)
                .username(user.getUsername())
                .expiryDate(expiry)
                .createdAt(now)
                .revoked(false)
                .build();
        tokenRepository.save(token);

        return tokenValue;
    }

    @Transactional
    public String generateRefreshToken(User user) {
        String tokenId = UUID.randomUUID().toString();
        Instant now = Instant.now();
        Instant expiry = now.plusMillis(refreshTokenExpiration);

        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(user.getUsername())
                .jwtID(tokenId)
                .issueTime(Date.from(now))
                .expirationTime(Date.from(expiry))
                .issuer("demo-app")
                .claim("type", "refresh_token")
                .build();

        JWSObject jwt = new JWSObject(
                new JWSHeader(JWSAlgorithm.HS256),
                new Payload(claims.toJSONObject())
        );

        try {
            jwt.sign(getSigner());
        } catch (JOSEException e) {
            throw new RuntimeException("Failed to sign refresh token", e);
        }

        String tokenValue = jwt.serialize();

        Token token = Token.builder()
                .tokenId(tokenId)
                .tokenValue(tokenValue)
                .tokenType(Token.TokenType.REFRESH_TOKEN)
                .username(user.getUsername())
                .expiryDate(expiry)
                .createdAt(now)
                .revoked(false)
                .build();
        tokenRepository.save(token);

        return tokenValue;
    }

    public boolean validateToken(String tokenValue) {
        try {
            SignedJWT jwt = SignedJWT.parse(tokenValue);

            if (!jwt.verify(getVerifier())) {
                return false;
            }

            String tokenId = jwt.getJWTClaimsSet().getJWTID();

            Optional<Token> tokenOpt = tokenRepository.findByTokenId(tokenId);
            if (tokenOpt.isEmpty()) {
                return false;
            }

            Token token = tokenOpt.get();
            if (token.isRevoked()) {
                return false;
            }
            if (token.isExpired()) {
                return false;
            }
            if (jwt.getJWTClaimsSet().getExpirationTime().before(new Date())) {
                return false;
            }

            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public Optional<String> getUsernameFromToken(String tokenValue) {
        if (!validateToken(tokenValue)) {
            return Optional.empty();
        }
        try {
            SignedJWT jwt = SignedJWT.parse(tokenValue);
            return Optional.ofNullable(jwt.getJWTClaimsSet().getSubject());
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    public boolean isRefreshToken(String tokenValue) {
        try {
            SignedJWT jwt = SignedJWT.parse(tokenValue);
            String type = jwt.getJWTClaimsSet().getStringClaim("type");
            return "refresh_token".equals(type);
        } catch (Exception e) {
            return false;
        }
    }

    @Transactional
    public boolean revokeToken(String tokenValue) {
        try {
            SignedJWT jwt = SignedJWT.parse(tokenValue);
            String tokenId = jwt.getJWTClaimsSet().getJWTID();

            Optional<Token> tokenOpt = tokenRepository.findByTokenId(tokenId);
            if (tokenOpt.isPresent()) {
                Token token = tokenOpt.get();
                token.revoke();
                tokenRepository.save(token);
                return true;
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    @Transactional
    public void revokeAllUserTokens(String username) {
        var tokens = tokenRepository.findByUsernameAndRevokedFalse(username);
        tokens.forEach(token -> {
            token.revoke();
            tokenRepository.save(token);
        });
    }

    @Transactional
    public void revokeAllRefreshTokens(String username) {
        var tokens = tokenRepository.findByUsernameAndRevokedFalse(username);
        tokens.stream()
                .filter(t -> t.getTokenType() == Token.TokenType.REFRESH_TOKEN)
                .forEach(token -> {
                    token.revoke();
                    tokenRepository.save(token);
                });
    }

    public Optional<Token> getTokenById(String tokenId) {
        return tokenRepository.findByTokenId(tokenId);
    }

    public long getAccessTokenExpiration() {
        return accessTokenExpiration;
    }

    public long getRefreshTokenExpiration() {
        return refreshTokenExpiration;
    }
}
