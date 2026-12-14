package com.coworkhub.presentation.dto;

import java.time.Instant;

/**
 * Cuerpo único de error de la API CoWorkHub.
 */
public record ErrorResponse(
        String error,
        String codigo,
        Instant timestamp
) {
}
