package com.coworkhub.business.service;

import com.coworkhub.presentation.dto.ApiDtos.LoginRequest;
import com.coworkhub.presentation.dto.ApiDtos.ProfileResponse;
import com.coworkhub.presentation.dto.ApiDtos.TokenResponse;

public interface AuthService {

    TokenResponse login(LoginRequest request);
    ProfileResponse profile(String username);
}
