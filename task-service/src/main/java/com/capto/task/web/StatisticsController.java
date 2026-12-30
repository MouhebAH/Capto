package com.capto.task.web;

import com.capto.task.application.EngagementService;
import com.capto.task.domain.Punctuality;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class StatisticsController {

    private final EngagementService service;

    StatisticsController(EngagementService service) {
        this.service = service;
    }

    @GetMapping("/statistics")
    PunctualityResponse statistics(@AuthenticationPrincipal Jwt token) {
        return PunctualityResponse.from(service.punctuality(token.getSubject()));
    }

    record PunctualityResponse(long settled, long onTime) {

        static PunctualityResponse from(Punctuality punctuality) {
            return new PunctualityResponse(punctuality.settled(), punctuality.onTime());
        }
    }
}
