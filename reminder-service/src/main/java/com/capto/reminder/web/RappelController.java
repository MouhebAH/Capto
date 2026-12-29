package com.capto.reminder.web;

import com.capto.reminder.application.PageResult;
import com.capto.reminder.application.ReminderService;
import com.capto.reminder.domain.RappelStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Read only: reminders are planned and cancelled by the events of task-service. */
@RestController
@RequestMapping("/rappels")
class RappelController {

    private final ReminderService service;

    RappelController(ReminderService service) {
        this.service = service;
    }

    @GetMapping
    PageResult<RappelResponse> list(
            @RequestParam(required = false) RappelStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.list(status, page, size).map(RappelResponse::from);
    }
}
