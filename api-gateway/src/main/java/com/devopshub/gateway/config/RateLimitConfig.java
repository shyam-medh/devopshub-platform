package com.devopshub.gateway.config;

import com.devopshub.gateway.filter.RateLimitFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

@Configuration
public class RateLimitConfig {

    @Bean
    public FilterRegistrationBean<RateLimitFilter> rateLimitFilter(GatewayProperties props) {
        FilterRegistrationBean<RateLimitFilter> registration = new FilterRegistrationBean<>(new RateLimitFilter(props.rateLimit()));
        registration.setEnabled(props.rateLimit().enabled());
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10); // right after the request-id filter, before security
        return registration;
    }
}
