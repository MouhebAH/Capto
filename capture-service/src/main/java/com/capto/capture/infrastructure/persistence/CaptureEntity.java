package com.capto.capture.infrastructure.persistence;

import com.capto.capture.domain.Capture;
import com.capto.capture.domain.CaptureSource;
import com.capto.capture.domain.CaptureStatus;
import com.capto.capture.domain.Suggestion;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Entity
@Table(name = "capture")
class CaptureEntity {

    @Id
    private UUID id;

    @Column(nullable = false, updatable = false)
    private String ownerId;

    @Column(nullable = false, updatable = false, columnDefinition = "text")
    private String text;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private CaptureSource source;

    @Column(nullable = false, updatable = false, length = 50)
    private String timeZone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private CaptureStatus status;

    @Column(nullable = false)
    private boolean duplicatesChecked;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "capture", cascade = CascadeType.ALL)
    @OrderBy("position")
    private List<SuggestionEntity> suggestions = new ArrayList<>();

    @Version
    private Integer version;

    protected CaptureEntity() {
    }

    CaptureEntity(Capture capture) {
        this.id = capture.id();
        this.ownerId = capture.ownerId();
        this.text = capture.text();
        this.source = capture.source();
        this.timeZone = capture.timeZone().getId();
        this.createdAt = capture.createdAt();
        update(capture);
    }

    /** Suggestions are never removed one by one, so only additions and changes are handled. */
    void update(Capture capture) {
        this.status = capture.status();
        this.duplicatesChecked = capture.duplicatesChecked();
        Map<UUID, SuggestionEntity> stored = suggestions.stream()
                .collect(Collectors.toMap(SuggestionEntity::getId, Function.identity()));
        for (Suggestion suggestion : capture.suggestions()) {
            SuggestionEntity entity = stored.get(suggestion.id());
            if (entity == null) {
                suggestions.add(new SuggestionEntity(this, suggestions.size(), suggestion));
            } else {
                entity.update(suggestion);
            }
        }
    }

    Capture toDomain() {
        return new Capture(id, ownerId, text, source, ZoneId.of(timeZone), status, duplicatesChecked, createdAt,
                suggestions.stream().map(SuggestionEntity::toDomain).toList());
    }
}
