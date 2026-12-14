package com.coworkhub.business.service.impl;

import com.coworkhub.business.exception.UnauthorizedOperationException;
import com.coworkhub.business.exception.ResourceNotFoundException;
import com.coworkhub.business.service.AuthService;
import com.coworkhub.persistence.entity.UserAccount;
import com.coworkhub.persistence.repository.UserAccountRepository;
import com.coworkhub.presentation.dto.ApiDtos.LoginRequest;
import com.coworkhub.presentation.dto.ApiDtos.ProfileResponse;
import com.coworkhub.presentation.dto.ApiDtos.TokenResponse;
import com.coworkhub.security.JwtService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AuthServiceImpl implements AuthService {

    private final AuthenticationManager authenticationManager;
    private final UserAccountRepository userAccountRepository;
    private final JwtService jwtService;

    public AuthServiceImpl(
            AuthenticationManager authenticationManager,
            UserAccountRepository userAccountRepository,
            JwtService jwtService) {
        this.authenticationManager = authenticationManager;
        this.userAccountRepository = userAccountRepository;
        this.jwtService = jwtService;
    }

    @Override
    public TokenResponse login(LoginRequest request) {
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.username(), request.password()));
        } catch (AuthenticationException exception) {
            throw new UnauthorizedOperationException("Usuario o contraseña inválidos");
        }
        UserAccount account = userAccountRepository.findByUsername(request.username())
                .orElseThrow(() -> new UnauthorizedOperationException("La cuenta autenticada ya no existe"));
        return new TokenResponse(jwtService.issue(account), "Bearer", jwtService.expiresInSeconds());
    }

    @Override
    public ProfileResponse profile(String username) {
        UserAccount account = userAccountRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Cuenta no encontrada"));
        Long memberId = account.getMember() == null ? null : account.getMember().getId();
        return new ProfileResponse(account.getUsername(), account.getRole(), memberId);
    }
}
