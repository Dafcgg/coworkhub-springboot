package com.coworkhub.config;

import jakarta.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Configuración central de beans de la aplicación: reloj del sistema,
 * codificador de contraseñas y validación temprana de parámetros críticos.
 */
@Configuration
public class AppConfig {

    private final String timezone;
    private final String jwtSecret;
    private final long jwtExpirationMinutes;

    public AppConfig(
            @Value("${app.timezone:America/Bogota}") String timezone,
            @Value("${app.jwt.secret}") String jwtSecret,
            @Value("${app.jwt.expiration-minutes:60}") long jwtExpirationMinutes) {
        this.timezone = timezone;
        this.jwtSecret = jwtSecret;
        this.jwtExpirationMinutes = jwtExpirationMinutes;
    }

    @PostConstruct
    public void validateConfiguration() {
        if (jwtSecret == null || jwtSecret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException(
                    "app.jwt.secret debe tener al menos 32 bytes para firma HMAC-SHA256");
        }
        if (jwtExpirationMinutes <= 0) {
            throw new IllegalStateException(
                    "app.jwt.expiration-minutes debe ser mayor que 0");
        }
        ZoneId.of(timezone);
    }

    @Bean
    @Primary
    public Clock appClock() {
        return Clock.system(ZoneId.of(timezone));
    }

    @Bean
    @Qualifier("utcClock")
    public Clock utcClock() {
        return Clock.systemUTC();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
