# JWT Authentication — Bài tập Lập trình Web (04_JWT.pdf)

Ứng dụng Spring Boot thực hành JWT theo file `04_JWT.pdf`:
**Demo JWT với Spring Boot — Security** (các Bước 1–10), đồng thời giữ lại
tính năng nâng cao đã có sẵn: **refresh token + revocation lưu trong DB bằng Nimbus JOSE+JWT**.

## Đã thực hiện theo 04_JWT.pdf

| Bước trong PDF | Nội dung | File |
|---|---|---|
| Bước 1 | Thêm dependency JJWT 0.12.6 (`jjwt-api`, `jjwt-impl`, `jjwt-jackson`) | `pom.xml` |
| Bước 2 | Tạo Entity `User` implements `UserDetails` (fullName, email, images, password, createdAt/updatedAt) | `model/User.java` |
| Bước 3 | Tạo Models: `LoginResponse`, `LoginUserModel`, `RegisterUserModel` | `dto/` |
| Bước 4 | `UserRepository`, `UserService`, `AuthenticationService`, `JwtService` (JJWT), `application.properties` (`security.jwt.secret-key`, `security.jwt.expiration-time`) | `repository/`, `service/`, `security/JwtService.java` |
| Bước 5 | `ApplicationConfiguration`: `UserDetailsService`, `PasswordEncoder` (BCrypt), `AuthenticationManager`, `AuthenticationProvider` | `security/ApplicationConfiguration.java` |
| Bước 6 | Class Filter `JwtAuthenticationFilter` (chấp nhận token JJWT) | `security/JwtAuthenticationFilter.java` |
| Bước 7 | `SecurityConfig`: stateless, CORS, permit `/auth/**`, `/login**`, `/user/**`, `/js/**`, `/images/**` | `security/SecurityConfig.java` |
| Bước 8 | `@RestController`: `POST /auth/signup`, `POST /auth/login`; `GET /users/me`, `GET /users/` | `controller/AuthenticationController.java`, `controller/UserController.java` |
| Bước 9 | Test bằng Postman: tạo tài khoản → đăng nhập nhận JWT → gọi `/users/me`, `/users` với header `Authorization: Bearer <token>` | — |
| Bước 10 | Ném Exception chuẩn `ProblemDetail`: BadCredentials 401, AccountStatus 403, AccessDenied 403, SignatureException 401, ExpiredJwtException 401, mặc định 500 | `exception/GlobalExceptionHandler.java` |
| Bước 10 | Render Ajax: `login.html`, `profile.html`, `mainjs.js` + `AuthController` gọi AJAX | `templates/`, `static/js/mainjs.js`, `controller/AuthController.java` |

### Tính năng nâng cao (giữ nguyên từ bản trước)

- **Nimbus JOSE+JWT**: access token (1h) + refresh token (24h) lưu DB
- **Refresh token rotation**, **revoke 1 token / revoke all tokens** của user
- Stateless authentication với Spring Security, **BCrypt** hash mật khẩu
- Endpoint: `POST /api/auth/login`, `/api/auth/refresh`, `/api/auth/logout`, `/api/auth/logout-all`

## Tech Stack

- Java 25, Spring Boot 4.2.0, Spring Security, Spring Data JPA, Thymeleaf
- PostgreSQL (thay MySQL trong bản demo của PDF)
- JJWT 0.12.6 + Nimbus JOSE+JWT 10.5, Lombok

## API Endpoints

### Theo 04_JWT.pdf (JJWT)

| Method | Endpoint | Mô tả |
|--------|----------|-------|
| POST | `/auth/signup` | Tạo tài khoản `{email, password, fullName}` |
| POST | `/auth/login` | Đăng nhập `{email, password}` → `{token, expiresIn}` |
| GET | `/users/me` | Thông tin user đang đăng nhập (cần Bearer token) |
| GET | `/users/` | Danh sách tất cả user (cần Bearer token) |
| GET | `/login` | Trang đăng nhập (Ajax) |
| GET | `/user/profile` | Trang profile (Ajax, gọi `/users/me`) |

**Login:**
```json
POST /auth/login
{ "email": "user", "password": "password" }

Response:
{ "token": "eyJhbGci...", "expiresIn": 3600000 }
```

**Gọi API bảo vệ:**
```
GET /users/me
Authorization: Bearer <token>
```

### Nâng cao (Nimbus, refresh/revocation)

| Method | Endpoint | Mô tả |
|--------|----------|-------|
| POST | `/api/auth/login` | Login username/password, trả access + refresh token |
| POST | `/api/auth/refresh` | Refresh token (rotate token cũ) |
| POST | `/api/auth/logout` | Thu hồi 1 token |
| POST | `/api/auth/logout-all` | Thu hồi toàn bộ token của user |

## Database Schema

### `users` table
| Cột | Kiểu | Mô tả |
|-----|------|-------|
| id | INTEGER | Primary key |
| full_name | VARCHAR(50) | Họ tên (theo Bước 2 trong PDF) |
| email | VARCHAR(100) | Unique, dùng làm username đăng nhập |
| images | VARCHAR(500) | Ảnh đại diện |
| password | VARCHAR | BCrypt hashed |
| role | VARCHAR | USER / ADMIN |
| created_at / updated_at | TIMESTAMP | Thời gian tạo/cập nhật |

> Lưu ý tương thích ngược: cột `username` cũ được map sang `email`
> (`User.getUsername()` trả về email). Nếu DB cũ đã có bảng `users`
> với cột `username`, hãy đổi tên cột thành `email` hoặc xóa bảng để Hibernate tạo lại.

### `tokens` table (Nimbus refresh/revocation)
| Cột | Kiểu | Mô tả |
|-----|------|-------|
| id | BIGINT | Primary key |
| token_id | VARCHAR | JWT ID (jti claim) |
| token_value | VARCHAR | Chuỗi JWT đầy đủ |
| token_type | VARCHAR | ACCESS_TOKEN hoặc REFRESH_TOKEN |
| username | VARCHAR | Chủ sở hữu token |
| expiry_date / created_at / revoked_at | TIMESTAMP | Thời gian |
| revoked | BOOLEAN | Trạng thái thu hồi |

## Token Lifecycle (Nimbus)

1. **Login**: xác thực → sinh access token (1h) + refresh token (24h) → lưu DB
2. **API Access**: gửi `Authorization: Bearer <token>` → kiểm tra chữ ký + DB (không revoked, không expired)
3. **Refresh**: gửi refresh token → thu hồi token cũ → cấp cặp mới
4. **Logout**: thu hồi token chỉ định hoặc toàn bộ token của user

## Configuration

```properties
server.port=8005

# Database (PostgreSQL)
spring.datasource.url=jdbc:postgresql://localhost:5432/Web_14_12_2026
spring.datasource.username=postgres
spring.datasource.password=...   # <-- sửa đúng mật khẩu PostgreSQL của bạn

# JWT (JJWT) — theo 04_JWT.pdf
security.jwt.secret-key=<Base64 secret, tạo tại https://www.devglan.com/online-tools/hmac-sha256-online>
security.jwt.expiration-time=3600000

# JWT (Nimbus refresh/revocation)
jwt.secret=your-secret-key-min-32-chars
jwt.expiration=3600000
jwt.refresh-token.expiration=86400000
```

## Default User

Seed tự động khi khởi động lần đầu (bảng `users` trống):
- Email/username: `user`
- Password: `password`
- Role: `USER`

## Project Structure

```
src/main/java/com/example/demo/
├── controller/
│   ├── AuthController.java            # Trang login/profile (Ajax)
│   ├── AuthenticationController.java # /auth/signup, /auth/login (JJWT)
│   ├── NimbusAuthController.java     # /api/auth/** (refresh/revocation)
│   └── UserController.java           # /users/me, /users/
├── dto/
│   ├── AuthResponse.java
│   ├── LoginResponse.java / LoginUserModel.java / RegisterUserModel.java
├── exception/
│   └── GlobalExceptionHandler.java   # ProblemDetail 401/403/500
├── model/
│   ├── Token.java
│   └── User.java                     # implements UserDetails
├── repository/
│   ├── TokenRepository.java
│   └── UserRepository.java
├── security/
│   ├── ApplicationConfiguration.java # UserDetailsService, AuthenticationManager...
│   ├── JwtAuthenticationFilter.java
│   ├── JwtService.java               # JJWT (theo PDF)
│   ├── NimbusJwtService.java         # Nimbus (refresh/revocation)
│   └── SecurityConfig.java
├── service/
│   ├── AuthService.java              # Nimbus login/refresh/logout
│   ├── AuthenticationService.java    # JJWT signup/authenticate
│   └── UserService.java
├── DemoApplication.java
└── DemoAppRunner.java                # Seed default user
src/main/resources/
├── templates/ login.html, profile.html
└── static/js/mainjs.js
```

## Running the Application

1. Bật PostgreSQL và tạo database `Web_14_12_2026`
2. Sửa `spring.datasource.password` trong `application.properties` đúng mật khẩu PostgreSQL của bạn
3. Chạy: `.\mvnw.cmd spring-boot:run` (ứng dụng chạy ở port **8005**)
4. Test nhanh:
   - Mở `http://localhost:8005/login` → đăng nhập `user` / `password` → trang profile hiển thị
   - Hoặc bằng Postman/curl: `POST /auth/login` → lấy `token` → gọi `GET /users/me` kèm `Authorization: Bearer <token>`
