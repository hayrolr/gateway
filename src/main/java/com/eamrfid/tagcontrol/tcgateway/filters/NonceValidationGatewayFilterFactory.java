package com.eamrfid.tagcontrol.tcgateway.filters;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.Duration;

/**
 * Custom GatewayFilterFactory to validate nonce tokens.
 * This filter prevents replay attacks by ensuring that a nonce is used only once.
 */
@Component
public class NonceValidationGatewayFilterFactory extends AbstractGatewayFilterFactory<NonceValidationGatewayFilterFactory.Config> {

    Logger logger = LoggerFactory.getLogger(NonceValidationGatewayFilterFactory.class);

    private static final String NONCE_TOKEN_HEADER = "x-nonce-token";
    private static final String NONCE_IV_HEADER = "x-nonce-iv";
    private static final String REDIS_NONCE_KEY_PREFIX = "nonce:";

    private final ReactiveStringRedisTemplate redisTemplate;

    public NonceValidationGatewayFilterFactory(ReactiveStringRedisTemplate redisTemplate) {
        super(Config.class);
        this.redisTemplate = redisTemplate;
    }

    @Override
    public GatewayFilter apply(Config config) {
        return (exchange, chain) -> {
            logger.debug("Applying NonceValidationFilter");
            String nonceToken = exchange.getRequest().getHeaders().getFirst(NONCE_TOKEN_HEADER);
            String nonceIv = exchange.getRequest().getHeaders().getFirst(NONCE_IV_HEADER);

            // If headers are not present, reject the request
            if (nonceToken == null || nonceToken.isEmpty() || nonceIv == null || nonceIv.isEmpty()) {
                logger.warn("Nonce headers are missing. Rejecting request.");
                return
                        this.onError(exchange, "Missing required security headers.", HttpStatus.BAD_REQUEST);
            }

            // The unique key for the nonce is a combination of the token and IV
            String nonceKey = REDIS_NONCE_KEY_PREFIX + nonceToken + ":" + nonceIv;

            // Try to add the nonce to Redis. If it's already there, the request is a replay.
            // The `setIfAbsent` operation is atomic.
            return redisTemplate.opsForValue()
                    .setIfAbsent(nonceKey, "1", Duration.ofMinutes(5)) // Set a TTL to auto-expire old nonces
                    .flatMap(isSet -> {
                        if (Boolean.TRUE.equals(isSet)) {
                            // Nonce was successfully set, it's a new request
                            logger.debug("Nonce is valid and has been cached. Proceeding with request.");
                            return chain.filter(exchange);
                        } else {
                            // Nonce was already in Redis, it's a replay attack
                            logger.warn("Replay attack detected for nonce: {}", nonceToken);
                            return this.onError(exchange, "Invalid security token (replay detected).", HttpStatus.UNAUTHORIZED);
                        }
                    });
        };
    }

    private Mono<Void> onError(ServerWebExchange exchange, String err, HttpStatus httpStatus) {
        exchange.getResponse().setStatusCode(httpStatus);
        return exchange.getResponse().setComplete();
    }

    // Configuration class for the filter (can be empty if no args are needed)
    public static class Config {
        // We can add configuration properties here if needed in the future
    }

}
