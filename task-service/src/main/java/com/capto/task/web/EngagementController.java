package com.capto.task.web;

import com.capto.task.application.EngagementService;
import com.capto.task.application.PageResult;
import com.capto.task.domain.EngagementStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/engagements")
class EngagementController {

    private final EngagementService service;

    EngagementController(EngagementService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    EngagementResponse create(@Valid @RequestBody CreateEngagementRequest request) {
        UUID id = request.id() == null ? UUID.randomUUID() : request.id();
        return EngagementResponse.from(service.create(id, request.title(), request.dueAt(), request.priority()));
    }

    @GetMapping
    PageResult<EngagementResponse> list(
            @RequestParam(required = false) EngagementStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.list(status, page, size).map(EngagementResponse::from);
    }

    @GetMapping("/{id}")
    EngagementResponse get(@PathVariable UUID id) {
        return EngagementResponse.from(service.get(id));
    }

    @PutMapping("/{id}")
    EngagementResponse edit(@PathVariable UUID id, @Valid @RequestBody EngagementRequest request) {
        return EngagementResponse.from(service.edit(id, request.title(), request.dueAt(), request.priority()));
    }

    @PostMapping("/{id}/complete")
    EngagementResponse complete(@PathVariable UUID id) {
        return EngagementResponse.from(service.complete(id));
    }

    @PostMapping("/{id}/reopen")
    EngagementResponse reopen(@PathVariable UUID id) {
        return EngagementResponse.from(service.reopen(id));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id) {
        service.delete(id);
    }
}
