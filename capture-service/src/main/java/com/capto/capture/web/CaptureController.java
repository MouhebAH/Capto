package com.capto.capture.web;

import com.capto.capture.application.CaptureService;
import com.capto.capture.application.PageResult;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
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
    CaptureResponse submit(@Valid @RequestBody CaptureRequest request) {
        ZoneId timeZone = request.timeZone() == null ? defaultTimeZone : request.timeZone();
        return CaptureResponse.from(service.submit(request.text(), request.source(), timeZone));
    }

    @GetMapping
    PageResult<CaptureResponse> list(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.list(page, size).map(CaptureResponse::from);
    }

    @GetMapping("/{id}")
    CaptureResponse get(@PathVariable UUID id) {
        return CaptureResponse.from(service.get(id));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id) {
        service.delete(id);
    }

    @PostMapping("/{id}/analysis")
    CaptureResponse retryAnalysis(@PathVariable UUID id) {
        return CaptureResponse.from(service.retryAnalysis(id));
    }

    @PostMapping("/{id}/suggestions/{suggestionId}/accept")
    CaptureResponse accept(@PathVariable UUID id, @PathVariable UUID suggestionId,
            @Valid @RequestBody AcceptSuggestionRequest request) {
        return CaptureResponse.from(
                service.accept(id, suggestionId, request.title(), request.dueAt(), request.priority()));
    }

    @PostMapping("/{id}/suggestions/{suggestionId}/reject")
    CaptureResponse reject(@PathVariable UUID id, @PathVariable UUID suggestionId) {
        return CaptureResponse.from(service.reject(id, suggestionId));
    }
}
