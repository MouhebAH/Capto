package com.capto.reminder;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/** The requests of the tests are sent by Mouheb, unless they name another user. */
@TestConfiguration(proxyBeanMethods = false)
public class SignedInUser {

    public static final String MOUHEB = "mouheb";

    public static RequestPostProcessor as(String user) {
        return jwt().jwt(token -> token.subject(user).claim("email", user + "@capto.test"));
    }

    @Bean
    MockMvcBuilderCustomizer signedInByDefault() {
        return builder -> builder.defaultRequest(get("/").with(as(MOUHEB)));
    }
}
