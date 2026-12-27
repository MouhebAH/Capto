package com.capto.capture.infrastructure.task;

import com.capto.capture.application.PageResult;
import com.capto.capture.domain.ExistingEngagement;
import com.capto.capture.domain.Priority;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.Instant;
import java.util.UUID;

/** The address of task-service comes from Eureka. */
@FeignClient("task-service")
interface TaskClient {

    @GetMapping("/engagements")
    PageResult<ExistingEngagement> list(@RequestParam String status, @RequestParam int page, @RequestParam int size);

    @PostMapping("/engagements")
    void create(@RequestBody NewEngagement engagement);

    record NewEngagement(UUID id, String title, Instant dueAt, Priority priority) {
    }
}
