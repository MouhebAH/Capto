package com.capto.capture.domain;

import java.time.Instant;
import java.util.UUID;

public record ExistingEngagement(UUID id, String title, Instant dueAt) {
}
