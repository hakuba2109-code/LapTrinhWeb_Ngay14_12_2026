package com.example.demo.controller;

import com.example.demo.dto.AuthResponse;
import com.example.demo.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class NimbusAuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@RequestBody AuthResponse.Credentials credentials) {
        AuthResponse response = authService.login(credentials.getUsername(), credentials.getPassword());
        return ResponseEntity.ok(response);
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(@RequestBody AuthResponse.Credentials credentials) {
        AuthResponse response = authService.refresh(credentials.getPassword());
        return ResponseEntity.ok(response);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestBody AuthResponse.Credentials credentials) {
        authService.logout(credentials.getPassword());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/logout-all")
    public ResponseEntity<Void> logoutAll(@RequestBody AuthResponse.Credentials credentials) {
        authService.logoutAll(credentials.getUsername());
        return ResponseEntity.ok().build();
    }
}
