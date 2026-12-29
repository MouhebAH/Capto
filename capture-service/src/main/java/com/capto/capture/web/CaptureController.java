package com.capto.capture.web;

import com.capto.capture.application.CaptureService;
import com.capto.capture.application.PageResult;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.ZoneId;
import java.util.UUID;

@RestController
@RequestMapping("/captures")
class CaptureController {

    private final CaptureService service;
    private final ZoneId defaultTimeZone;

    CaptureController(CaptureService service, @Value("${capto.default-time-zone}") String defaultTimeZone) {
        this.service = service;
        this.defaultTimeZone = ZoneId.of(defaultTimeZone);
    }

    /** A failed analysis still answers 201: the message is saved, with the status FAILED. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    CaptureResponse submit(@AuthenticationPrincipal Jwt token, @Valid @RequestBody CaptureRequest request) {
        ZoneId timeZone = request.timeZone() == null ? defaultTimeZone : request.timeZone();
        return CaptureResponse.from(
                service.submit(token.getSubject(), request.text(), request.source(), timeZone));
    }

    @GetMapping
    PageResult<CaptureResponse> list(
            @AuthenticationPrincipal Jwt token,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.list(token.getSubject(), page, size).map(CaptureResponse::from);
    }

    @GetMapping("/{id}")
    CaptureResponse get(@AuthenticationPrincipal Jwt token, @PathVariable UUID id) {
        return CaptureResponse.from(service.get(token.getSubject(), id));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal Jwt token, @PathVariable UUID id) {
        service.delete(token.getSubject(), id);
    }

    @PostMapping("/{id}/analysis")
    CaptureResponse retryAnalysis(@AuthenticationPrincipal Jwt token, @PathVariable UUID id) {
        return CaptureResponse.from(service.retryAnalysis(token.getSubject(), id));
    }

    @PostMapping("/{id}/suggestions/{suggestionId}/accept")
    CaptureResponse accept(@AuthenticationPrincipal Jwt token, @PathVariable UUID id,
            @PathVariable UUID suggestionId,
            @Valid @RequestBody AcceptSuggestionRequest request) {
        return CaptureResponse.from(
                service.accept(token.getSubject(), id, suggestionId, request.title(), request.dueAt(),
                        request.priority()));
    }

    @PostMapping("/{id}/suggestions/{suggestionId}/reject")
    CaptureResponse reject(@AuthenticationPrincipal Jwt token, @PathVariable UUID id,
            @PathVariable UUID suggestionId) {
        return CaptureResponse.from(service.reject(token.getSubject(), id, suggestionId));
    }
}
