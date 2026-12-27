package com.capto.capture.web;

import com.capto.capture.domain.Priority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/** Final values of the engagement, corrected or not by the user. */
public record AcceptSuggestionRequest(
        @NotBlank @Size(max = 200) String title,
        @NotNull Instant dueAt,
        @NotNull Priority priority) {
}
