package com.capto.capture.web;

import com.capto.capture.application.CaptureService;
import com.capto.capture.application.CaptureStatistics;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.ZoneId;

@RestController
class StatisticsController {

    private final CaptureService service;
    private final ZoneId defaultTimeZone;

    StatisticsController(CaptureService service, @Value("${capto.default-time-zone}") String defaultTimeZone) {
        this.service = service;
        this.defaultTimeZone = ZoneId.of(defaultTimeZone);
    }

    @GetMapping("/statistics")
    CaptureStatistics statistics(@AuthenticationPrincipal Jwt token, @RequestParam(required = false) ZoneId timeZone) {
        return service.statistics(token.getSubject(), timeZone == null ? defaultTimeZone : timeZone);
    }
}
