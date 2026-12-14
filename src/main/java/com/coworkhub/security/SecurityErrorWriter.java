package com.coworkhub.security;

import com.coworkhub.presentation.dto.ErrorResponse;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class SecurityErrorWriter {

    private final ObjectMapper objectMapper;
    private final Clock utcClock;

    public SecurityErrorWriter(ObjectMapper objectMapper, @org.springframework.beans.factory.annotation.Qualifier("utcClock")
            Clock utcClock) {
        this.objectMapper = objectMapper;
        this.utcClock = utcClock;
    }

    public void write(HttpStatus status, String code, String message, jakarta.servlet.http.HttpServletResponse response)
            throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getOutputStream(), new ErrorResponse(message, code, Instant.now(utcClock)));
    }
}
