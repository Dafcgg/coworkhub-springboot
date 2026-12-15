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
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/auth")
@Tag(name = "Auth", description = "Inicio de sesión y perfil autenticado")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    @Operation(
            summary = "Iniciar sesión",
            description = "Valida usuario y contraseña y devuelve un JWT válido durante 60 minutos.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    content = @Content(examples = @ExampleObject(
                    value = "{\"username\":\"admin\",\"password\":\"CoWorkHub123!\"}"))))
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/perfil")
    @Operation(summary = "Consultar perfil autenticado", security = @SecurityRequirement(name = "bearerAuth"))
    public ProfileResponse profile(Authentication authentication) {
        return authService.profile(authentication.getName());
    }
}
