package com.capto.gateway;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity.CsrfSpec;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;

import java.net.URI;

/** First check of the token. It is then forwarded to the services, which check it again. */
@Configuration(proxyBeanMethods = false)
@EnableWebFluxSecurity
class SecurityConfiguration {

    private static final String[] WEB_PAGE =
            {"/", "/*.html", "/*.js", "/*.css", "/*.svg", "/settings", "/webjars/**"};

    @Bean
    SecurityWebFilterChain security(ServerHttpSecurity http,
            @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}") URI issuer) {
        // The page only runs its own scripts, and only talks to the gateway and to Keycloak.
        String policy = "default-src 'self'; connect-src 'self' %s://%s; frame-ancestors 'none'; base-uri 'none'"
                .formatted(issuer.getScheme(), issuer.getAuthority());
        return http
                .authorizeExchange(exchange -> exchange
                        .pathMatchers("/actuator/health").permitAll()
                        .pathMatchers(HttpMethod.GET, WEB_PAGE).permitAll()
                        .anyExchange().authenticated())
                .oauth2ResourceServer(server -> server.jwt(Customizer.withDefaults()))
                .securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
                // Requests are authenticated by a header and not by a cookie, so they cannot be forged.
                .csrf(CsrfSpec::disable)
                .headers(headers -> headers.contentSecurityPolicy(csp -> csp.policyDirectives(policy)))
                .build();
    }
}
