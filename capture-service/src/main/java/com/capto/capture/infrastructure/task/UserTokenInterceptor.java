package com.capto.capture.infrastructure.task;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/** Calls task-service in the name of the signed-in user, who only finds their own engagements there. */
@Component
class UserTokenInterceptor implements RequestInterceptor {

    @Override
    public void apply(RequestTemplate request) {
        if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken user) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + user.getToken().getTokenValue());
        }
    }
}
