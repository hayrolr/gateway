package com.eamrfid.tagcontrol.tcgateway.config;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import reactor.core.publisher.Mono;

import java.util.Objects;

/**
 * Configuration for Spring Cloud Gateway's Request Rate Limiter.
 * Defines how to resolve the key for rate limiting.
 */
@Configuration
public class RateLimiterConfig {

    private static final String API_KEY_HEADER = "x-api-key";

    /**
     * Creates a KeyResolver bean that uses the 'x-api-key' header to identify clients
     * for rate limiting. This ensures each client application (web, mobile, etc.)
     * gets its own bucket of requests.
     *
     * @return A KeyResolver that extracts the client key from the request header.
     */
    @Bean
    public KeyResolver apiKeyResolver() {
        return exchange -> {
            HttpHeaders headers = exchange.getRequest().getHeaders();
            String apiKey = headers.getFirst(API_KEY_HEADER);
            // If the header is missing, we can deny the request or use a default key.
            // Using the IP as a fallback if the API key is not present.
            if (apiKey == null || apiKey.isEmpty()) {
                return Mono.just(Objects.requireNonNull(exchange.getRequest().getRemoteAddress()).getAddress().getHostAddress());
            }
            return Mono.just(apiKey);
        };
    }
}
