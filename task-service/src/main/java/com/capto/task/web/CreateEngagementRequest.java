package com.capto.task.web;

import com.capto.task.domain.Priority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

/** The id is optional. A client that may retry sends its own to avoid creating the engagement twice. */
public record CreateEngagementRequest(
        UUID id,
        @NotBlank @Size(max = 200) String title,
        @NotNull Instant dueAt,
        @NotNull Priority priority) {
}
