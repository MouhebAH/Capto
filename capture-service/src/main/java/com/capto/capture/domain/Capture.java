package com.capto.capture.domain;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;

/**
 * A message pasted by the user, with the tasks found in it.
 *
 * @param timeZone          zone in which the dates of the message are read
 * @param duplicatesChecked false when task-service could not be reached during the analysis
 */
public record Capture(
        UUID id,
        String ownerId,
        String text,
        CaptureSource source,
        ZoneId timeZone,
        CaptureStatus status,
        boolean duplicatesChecked,
        Instant createdAt,
        List<Suggestion> suggestions) {

    public Capture {
        suggestions = List.copyOf(suggestions);
    }

    public static Capture submit(String ownerId, String text, CaptureSource source, ZoneId timeZone,
            Instant now) {
        return new Capture(UUID.randomUUID(), ownerId, text, source, timeZone, CaptureStatus.PENDING, false,
                now, List.of());
    }

    public Capture analyzed(List<Suggestion> found, boolean duplicatesChecked) {
        requireNotAnalyzed();
        return new Capture(id, ownerId, text, source, timeZone, CaptureStatus.ANALYZED, duplicatesChecked, createdAt,
                found);
    }

    public Capture failed() {
        requireNotAnalyzed();
        return new Capture(id, ownerId, text, source, timeZone, CaptureStatus.FAILED, false, createdAt, List.of());
    }

    public void requireNotAnalyzed() {
        if (status == CaptureStatus.ANALYZED) {
            throw new InvalidTransitionException("Capture " + id + " is already analyzed");
        }
    }

    public Optional<Suggestion> suggestion(UUID suggestionId) {
        return suggestions.stream().filter(suggestion -> suggestion.id().equals(suggestionId)).findFirst();
    }

    public Capture accept(UUID suggestionId, String title, Instant dueAt, Priority priority) {
        return replace(suggestionId, suggestion -> suggestion.accept(title, dueAt, priority));
    }

    public Capture reject(UUID suggestionId) {
        return replace(suggestionId, Suggestion::reject);
    }

    private Capture replace(UUID suggestionId, UnaryOperator<Suggestion> change) {
        List<Suggestion> updated = suggestions.stream()
                .map(suggestion -> suggestion.id().equals(suggestionId) ? change.apply(suggestion) : suggestion)
                .toList();
        return new Capture(id, ownerId, text, source, timeZone, status, duplicatesChecked, createdAt, updated);
    }
}
