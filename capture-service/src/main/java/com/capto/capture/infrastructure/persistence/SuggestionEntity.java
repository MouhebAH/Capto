package com.capto.capture.infrastructure.persistence;

import com.capto.capture.domain.Priority;
import com.capto.capture.domain.Suggestion;
import com.capto.capture.domain.SuggestionStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "suggestion")
class SuggestionEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "capture_id", updatable = false)
    private CaptureEntity capture;

    @Column(nullable = false, updatable = false)
    private int position;

    @Column(nullable = false, length = 200)
    private String title;

    private Instant dueAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Priority priority;

    private UUID duplicateOf;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private SuggestionStatus status;

    @Column(nullable = false)
    private boolean edited;

    protected SuggestionEntity() {
    }

    SuggestionEntity(CaptureEntity capture, int position, Suggestion suggestion) {
        this.id = suggestion.id();
        this.capture = capture;
        this.position = position;
        update(suggestion);
    }

    void update(Suggestion suggestion) {
        this.title = suggestion.title();
        this.dueAt = suggestion.dueAt();
        this.priority = suggestion.priority();
        this.duplicateOf = suggestion.duplicateOf();
        this.status = suggestion.status();
        this.edited = suggestion.edited();
    }

    UUID getId() {
        return id;
    }

    Suggestion toDomain() {
        return new Suggestion(id, title, dueAt, priority, duplicateOf, status, edited);
    }
}
