package com.devopshub.notification.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class NotificationBeansConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
