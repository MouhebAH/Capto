package com.capto.capture.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * A task found in a message, waiting for the user's decision.
 *
 * @param dueAt       null when the message gives no deadline, the user then sets it when accepting
 * @param duplicateOf engagement that already looks the same, or null
 * @param edited      true when the user corrected the suggestion before accepting it
 */
public record Suggestion(
        UUID id,
        String title,
        Instant dueAt,
        Priority priority,
        UUID duplicateOf,
        SuggestionStatus status,
        boolean edited) {

    public static Suggestion of(String title, Instant dueAt, Priority priority, UUID duplicateOf) {
        return new Suggestion(UUID.randomUUID(), title, dueAt, priority, duplicateOf, SuggestionStatus.PENDING, false);
    }

    /** Takes the values confirmed by the user, only to know whether they differ from what was suggested. */
    Suggestion accept(String finalTitle, Instant finalDueAt, Priority finalPriority) {
        requirePending();
        boolean changed = !title.equals(finalTitle.strip())
                || !Objects.equals(dueAt, finalDueAt)
                || priority != finalPriority;
        return new Suggestion(id, title, dueAt, priority, duplicateOf, SuggestionStatus.ACCEPTED, changed);
    }

    Suggestion reject() {
        requirePending();
        return new Suggestion(id, title, dueAt, priority, duplicateOf, SuggestionStatus.REJECTED, false);
    }

    private void requirePending() {
        if (status != SuggestionStatus.PENDING) {
            throw new InvalidTransitionException("Suggestion " + id + " is already " + status.name().toLowerCase());
        }
    }
}
