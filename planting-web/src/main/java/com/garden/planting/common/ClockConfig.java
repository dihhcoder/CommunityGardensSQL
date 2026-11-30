package com.garden.planting.common;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** "Today" is the garden's local date, whatever time zone the server runs in. */
@Configuration
public class ClockConfig {

    public static final ZoneId GARDEN_ZONE = ZoneId.of("Asia/Manila");

    @Bean
    public Clock clock() {
        return Clock.system(GARDEN_ZONE);
    }
}
