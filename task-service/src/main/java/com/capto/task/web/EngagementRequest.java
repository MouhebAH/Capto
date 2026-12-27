package com.capto.task.web;

import com.capto.task.domain.Priority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record EngagementRequest(
        @NotBlank @Size(max = 200) String title,
        @NotNull Instant dueAt,
        @NotNull Priority priority) {
}
