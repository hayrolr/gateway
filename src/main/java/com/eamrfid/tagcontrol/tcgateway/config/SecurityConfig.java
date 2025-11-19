package com.eamrfid.tagcontrol.tcgateway.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.util.matcher.PathPatternParserServerWebExchangeMatcher;

/**
 * Configures the security rules for the API Gateway.
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    // Decoder source (dev: http://localhost:9000/oauth2/jwks; docker: ${EXTERNAL_BASE_URL}/oauth2/jwks)
    @Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri}")
    private String jwkSetUri;

    // Issuer path used by gateway to expose tcidp (dev: /tcidp; docker: ${TCIDP_ISSUER_PATH:/tcidp})
    @Value("${gate.idp.issuer-path}")
    private String tcidpIssuerPath;

    // 1) Pure pass-through for IdP paths — NO resource-server auth here
    @Bean
    @Order(0)
    SecurityWebFilterChain idpPassthrough(ServerHttpSecurity http) {
        http
                .securityMatcher(new PathPatternParserServerWebExchangeMatcher("/tcidp/**"))
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .authorizeExchange(ex -> ex.anyExchange().permitAll());
        // IMPORTANT: do NOT call http.oauth2ResourceServer(...) in this chain
        return http.build();
    }

    @Bean // bean name = springSecurityFilterChain, order 1.
    @Order(1)
    public SecurityWebFilterChain springSecurityFilterChain(ServerHttpSecurity http) {
        return http
                .authorizeExchange(exchanges -> exchanges
                        // PUBLIC: AS/IdP metadata & entry points
                        .pathMatchers(
                                "/.well-known/**",
                                "/oauth2/**",
                                "/login/**",
                                "/logout",
                                "/saml2/**",
                                "/idp/**",
                                // allow the issuer mount path (e.g., /tcidp/**) that gateway rewrites to tcidp
                                tcidpIssuerPath + "/**",
                                "/actuator/health",
                                "/actuator/health/**",
                                // keep ops public only if you intend to hit it without a JWT (you used Basic auth via the route)
                                "/ops/**",
                                "/default-ui.css",
                                "/v1/preferences/1/companyInfo",
                                "/v1/reports/download/**"
                        ).permitAll()
                        // EVERYTHING ELSE requires a valid JWT at the edge
                        .anyExchange().authenticated()
                )
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults())) // uses the bean below
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .build();
    }

    @Bean
    public ReactiveJwtDecoder jwtDecoder() {
        // Constructed at startup; JWKS is fetched lazily on first verification
        return NimbusReactiveJwtDecoder.withJwkSetUri(jwkSetUri).build();
    }

}