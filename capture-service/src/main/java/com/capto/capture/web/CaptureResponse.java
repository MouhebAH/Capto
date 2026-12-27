package com.capto.capture.web;

import com.capto.capture.domain.Capture;
import com.capto.capture.domain.CaptureSource;
import com.capto.capture.domain.CaptureStatus;
import com.capto.capture.domain.Priority;
import com.capto.capture.domain.Suggestion;
import com.capto.capture.domain.SuggestionStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CaptureResponse(
        UUID id,
        String text,
        CaptureSource source,
        String timeZone,
        CaptureStatus status,
        boolean duplicatesChecked,
        Instant createdAt,
        List<SuggestionResponse> suggestions) {

    static CaptureResponse from(Capture capture) {
        return new CaptureResponse(capture.id(), capture.text(), capture.source(), capture.timeZone().getId(),
                capture.status(), capture.duplicatesChecked(), capture.createdAt(),
                capture.suggestions().stream().map(SuggestionResponse::from).toList());
    }

    public record SuggestionResponse(
            UUID id,
            String title,
            Instant dueAt,
            Priority priority,
            UUID duplicateOf,
            SuggestionStatus status,
            boolean edited) {

        static SuggestionResponse from(Suggestion suggestion) {
            return new SuggestionResponse(suggestion.id(), suggestion.title(), suggestion.dueAt(),
                    suggestion.priority(), suggestion.duplicateOf(), suggestion.status(), suggestion.edited());
        }
    }
}
