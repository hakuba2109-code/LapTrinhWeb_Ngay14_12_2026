# JWT Authentication with Nimbus Library

Spring Boot application implementing JWT authentication using the **Nimbus JOSE+JWT** library (v10.5) with token management in PostgreSQL database.

## Features

- **Nimbus JOSE+JWT** library for token generation and validation (replacing JJWT)
- **Access Token** and **Refresh Token** management
- **Token Revocation** stored in database (revoke single token or all user tokens)
- **Refresh Token Rotation** - old refresh tokens are revoked on refresh
- **Stateless Authentication** with Spring Security
- **BCrypt** password hashing

## Tech Stack

- Java 25
- Spring Boot 4.2.0
- Spring Security
- Spring Data JPA
- PostgreSQL
- Nimbus JOSE+JWT 10.5
- Lombok

## API Endpoints

### Authentication

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/auth/login` | Login with username/password, returns access + refresh tokens |
| POST | `/api/auth/refresh` | Refresh tokens using refresh token (rotates tokens) |
| POST | `/api/auth/logout` | Revoke a specific token |
| POST | `/api/auth/logout-all` | Revoke all tokens for a user |

### Request/Response Examples

**Login:**
```json
POST /api/auth/login
{
  "username": "user",
  "password": "password"
}

Response:
{
  "accessToken": "eyJhbGci...",
  "refreshToken": "eyJhbGci...",
  "accessTokenExpiresAt": "2026-12-14T...",
  "refreshTokenExpiresAt": "2026-12-15T..."
}
```

**Refresh Token:**
```json
POST /api/auth/refresh
{
  "username": "user",
  "password": "<refresh-token-value>"
}
```

**Logout (revoke token):**
```json
POST /api/auth/logout
{
  "username": "user",
  "password": "<token-to-revoke>"
}
```

## Database Schema

### `users` table
| Column | Type | Description |
|--------|------|-------------|
| id | BIGINT | Primary key |
| username | VARCHAR | Unique username |
| password | VARCHAR | BCrypt hashed password |
| role | VARCHAR | User role (e.g., USER, ADMIN) |

### `tokens` table
| Column | Type | Description |
|--------|------|-------------|
| id | BIGINT | Primary key |
| token_id | VARCHAR | JWT ID (jti claim) |
| token_value | VARCHAR | Full JWT token string |
| token_type | VARCHAR | ACCESS_TOKEN or REFRESH_TOKEN |
| username | VARCHAR | Token owner |
| expiry_date | TIMESTAMP | Token expiration |
| created_at | TIMESTAMP | Token creation time |
| revoked | BOOLEAN | Revocation status |
| revoked_at | TIMESTAMP | Revocation timestamp |

## Token Lifecycle

1. **Login**: User authenticates → generates access token (1h) + refresh token (24h) → both stored in DB
2. **API Access**: Client sends access token in `Authorization: Bearer <token>` header → validated against DB (not revoked, not expired)
3. **Refresh**: Client sends refresh token → validated → old refresh token revoked → new token pair issued
4. **Logout**: Specific token or all user tokens revoked in DB

## Configuration

```properties
# Database
spring.datasource.url=jdbc:postgresql://localhost:5432/Web_14_12_2026
spring.datasource.username=postgres
spring.datasource.password=...

# JWT
jwt.secret=your-secret-key-min-32-chars
jwt.expiration=3600000          # 1 hour (ms)
jwt.refresh-token.expiration=86400000  # 24 hours (ms)
```

## Default User

A default user is seeded on first startup:
- Username: `user`
- Password: `password`
- Role: `USER`

## Project Structure

```
src/main/java/com/example/demo/
├── controller/
│   └── AuthController.java      # REST endpoints
├── dto/
│   └── AuthResponse.java        # Request/Response DTOs
├── model/
│   ├── Token.java               # Token entity (DB storage)
│   └── User.java                # User entity
├── repository/
│   ├── TokenRepository.java
│   └── UserRepository.java
├── security/
│   ├── NimbusJwtService.java    # Nimbus JWT generation/validation
│   ├── JwtAuthenticationFilter.java
│   └── SecurityConfig.java
├── service/
│   └── AuthService.java         # Business logic
├── DemoApplication.java
└── DemoAppRunner.java           # Seeds default user
```

## Nimbus API Usage

This project uses Nimbus JOSE+JWT 10.x API:

```java
// Creating a JWT
JWTClaimsSet claims = new JWTClaimsSet.Builder()
    .subject(username)
    .jwtID(tokenId)
    .issueTime(Date.from(now))
    .expirationTime(Date.from(expiry))
    .build();

JWSObject jwt = new JWSObject(
    new JWSHeader(JWSAlgorithm.HS256),
    new Payload(claims.toJSONObject())
);
jwt.sign(new MACSigner(secret.getBytes(StandardCharsets.UTF_8)));
String token = jwt.serialize();

// Parsing and verifying
SignedJWT signedJWT = SignedJWT.parse(token);
boolean valid = signedJWT.verify(new MACVerifier(secret.getBytes(StandardCharsets.UTF_8)));
JWTClaimsSet claimsSet = signedJWT.getJWTClaimsSet();
```

## Running the Application

1. Ensure PostgreSQL is running with database `Web_14_12_2026`
2. Update `application.properties` with your database credentials
3. Run: `.\mvnw.cmd spring-boot:run`
4. Test endpoints with Postman or curl
