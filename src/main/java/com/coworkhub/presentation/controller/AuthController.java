package com.coworkhub.presentation.controller;

import com.coworkhub.business.service.AuthService;
import com.coworkhub.presentation.dto.ApiDtos.LoginRequest;
import com.coworkhub.presentation.dto.ApiDtos.ProfileResponse;
import com.coworkhub.presentation.dto.ApiDtos.TokenResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/perfil")
    public ProfileResponse profile(Authentication authentication) {
        return authService.profile(authentication.getName());
    }
}
