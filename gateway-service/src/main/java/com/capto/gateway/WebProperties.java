package com.capto.gateway;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** What the web page needs to sign in. The addresses are those seen by the browser. */
@ConfigurationProperties("capto.web")
record WebProperties(String keycloakUrl, String realm, String clientId) {
}
