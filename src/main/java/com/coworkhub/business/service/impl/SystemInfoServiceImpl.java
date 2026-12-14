package com.coworkhub.business.service.impl;

import com.coworkhub.business.service.SystemInfoService;
import java.time.Clock;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

/**
 * Implementación de {@link SystemInfoService} con inyección por constructor.
 */
@Service
public class SystemInfoServiceImpl implements SystemInfoService {

    private final Clock appClock;
    private final Clock utcClock;

    public SystemInfoServiceImpl(
            Clock appClock,
            @Qualifier("utcClock") Clock utcClock) {
        this.appClock = appClock;
        this.utcClock = utcClock;
    }

    @Override
    public Instant currentUtcInstant() {
        return utcClock.instant();
    }

    @Override
    public String activeTimezone() {
        return appClock.getZone().getId();
    }
}
