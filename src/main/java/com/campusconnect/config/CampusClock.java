package com.campusconnect.config;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.validation.autoconfigure.ValidationConfigurationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class CampusClock {
    private final Clock clock;

    public CampusClock(@Value("${campus.zone}") String zone) {
        this.clock = Clock.system(ZoneId.of(zone));
    }

    public LocalDateTime now() { return LocalDateTime.now(clock); }

    @Bean
    ValidationConfigurationCustomizer campusValidationClock() {
        return configuration -> configuration.clockProvider(() -> clock);
    }
}
