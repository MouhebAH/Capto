package com.capto.task.infrastructure.messaging;

import java.time.Instant;
import java.util.UUID;

record EngagementConfirme(UUID engagementId, String ownerId, String ownerEmail, String title, Instant dueAt) {
}
