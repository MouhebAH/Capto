package com.capto.gateway;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity.CsrfSpec;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;

/** First check of the token. It is then forwarded to the services, which check it again. */
@Configuration(proxyBeanMethods = false)
@EnableWebFluxSecurity
@EnableConfigurationProperties(WebProperties.class)
class SecurityConfiguration {

    /** The page is public, it only shows data once the user has signed in. */
    private static final String[] WEB_PAGE =
            {"/", "/index.html", "/icon.svg", "/app/**", "/webjars/**", "/web-configuration"};

    /** The page only runs its own scripts, and only talks to the gateway and to Keycloak. */
    private static final String CONTENT_SECURITY_POLICY = "default-src 'none'; script-src 'self'; style-src 'self'; "
            + "img-src 'self'; connect-src 'self' %s; base-uri 'none'; form-action 'none'; frame-ancestors 'none'";

    @Bean
    SecurityWebFilterChain security(ServerHttpSecurity http, WebProperties web) {
        return http
                .authorizeExchange(exchange -> exchange
                        .pathMatchers("/actuator/health").permitAll()
                        .pathMatchers(WEB_PAGE).permitAll()
                        .anyExchange().authenticated())
                .oauth2ResourceServer(server -> server.jwt(Customizer.withDefaults()))
                .securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
                .headers(headers -> headers.contentSecurityPolicy(policy ->
                        policy.policyDirectives(CONTENT_SECURITY_POLICY.formatted(web.keycloakUrl()))))
                // Requests are authenticated by a header and not by a cookie, so they cannot be forged.
                .csrf(CsrfSpec::disable)
                .build();
    }
}
