package com.teamup.auth.controller;

import com.teamup.auth.dto.AuthResponse;
import com.teamup.auth.dto.LoginRequest;
import com.teamup.auth.dto.RegisterRequest;
import com.teamup.auth.dto.UserSummaryDto;
import com.teamup.auth.security.AuthPrincipal;
import com.teamup.auth.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/me")
    public UserSummaryDto me(@AuthenticationPrincipal AuthPrincipal principal) {
        return authService.getUserSummary(principal.getUserId());
    }
}

