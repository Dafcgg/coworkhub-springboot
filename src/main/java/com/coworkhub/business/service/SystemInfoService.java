package com.coworkhub.business.service;

import java.time.Instant;

/**
 * Servicio base de estado e información temporal de la aplicación.
 */
public interface SystemInfoService {

    Instant currentUtcInstant();

    String activeTimezone();
}
