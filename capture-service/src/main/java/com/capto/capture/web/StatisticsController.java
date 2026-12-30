package com.capto.capture.web;

import com.capto.capture.application.StatisticsService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.ZoneId;

@RestController
class StatisticsController {

    private final StatisticsService service;
    private final ZoneId defaultTimeZone;

    StatisticsController(StatisticsService service, @Value("${capto.default-time-zone}") String defaultTimeZone) {
        this.service = service;
        this.defaultTimeZone = ZoneId.of(defaultTimeZone);
    }

    @GetMapping("/statistics")
    CaptureStatisticsResponse statistics(@AuthenticationPrincipal Jwt token,
            @RequestParam(required = false) ZoneId timeZone) {
        return CaptureStatisticsResponse.from(
                service.of(token.getSubject(), timeZone == null ? defaultTimeZone : timeZone));
    }
}
