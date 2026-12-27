package com.capto.capture.application;

import com.capto.capture.domain.Priority;

import java.time.Instant;

public record ExtractedTask(String title, Instant dueAt, Priority priority) {
}
