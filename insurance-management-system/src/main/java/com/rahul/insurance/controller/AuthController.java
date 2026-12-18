package com.rahul.insurance.controller;

import com.rahul.insurance.dto.AuthResponse;
import com.rahul.insurance.dto.LoginRequest;
import com.rahul.insurance.dto.RegisterRequest;
import com.rahul.insurance.dto.UserResponse;
import com.rahul.insurance.security.ClientIp;
import com.rahul.insurance.security.CurrentUser;
import com.rahul.insurance.service.AuthService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Auth", description = "Sign up, log in, and get the current user")
public class AuthController {

    private final AuthService authService;
    private final CurrentUser currentUser;

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request, HttpServletRequest http) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request, ClientIp.of(http)));
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        return authService.login(request, ClientIp.of(http));
    }

    @GetMapping("/me")
    public UserResponse me() {
        return authService.me(currentUser.get().id());
    }
}
