package com.capto.capture.application;

import com.capto.capture.domain.Capture;
import com.capto.capture.domain.CaptureSource;
import com.capto.capture.domain.CaptureStatus;
import com.capto.capture.domain.ExistingEngagement;
import com.capto.capture.domain.InvalidTransitionException;
import com.capto.capture.domain.Priority;
import com.capto.capture.domain.Suggestion;
import com.capto.capture.domain.SuggestionStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.transaction.support.TransactionOperations;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class CaptureServiceTest {

    private static final String USER = "mouheb";
    private static final Instant NOW = Instant.parse("2026-12-27T10:00:00Z");
    private static final Instant DEADLINE = Instant.parse("2026-12-31T22:59:00Z");
    private static final ZoneId TUNIS = ZoneId.of("Africa/Tunis");

    private final MessageAnalyzer analyzer = Mockito.mock();
    private final EngagementGateway engagements = Mockito.mock();
    private final CaptureService service = new CaptureService(new InMemoryRepository(), analyzer, engagements,
            TransactionOperations.withoutTransaction(), Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void analyzerFindsOneTask() {
        given(analyzer.analyze("message", NOW, TUNIS))
                .willReturn(List.of(new ExtractedTask("Submit the report", DEADLINE, Priority.HIGH)));
    }

    @Test
    void marksASuggestionThatAlreadyExists() {
        UUID existing = UUID.randomUUID();
        given(engagements.findOpen())
                .willReturn(List.of(new ExistingEngagement(existing, "submit the report", DEADLINE)));

        Capture capture = submit();

        assertThat(capture.status()).isEqualTo(CaptureStatus.ANALYZED);
        assertThat(capture.duplicatesChecked()).isTrue();
        assertThat(capture.suggestions()).singleElement()
                .extracting(Suggestion::duplicateOf).isEqualTo(existing);
    }

    @Test
    void stillSuggestsWhenTaskServiceIsDown() {
        given(engagements.findOpen()).willThrow(new TaskServiceException(null));

        Capture capture = submit();

        assertThat(capture.status()).isEqualTo(CaptureStatus.ANALYZED);
        assertThat(capture.duplicatesChecked()).isFalse();
        assertThat(capture.suggestions()).hasSize(1);
    }

    @Test
    void keepsTheMessageWhenTheAnalysisFailsAndAllowsARetry() {
        given(analyzer.analyze("message", NOW, TUNIS))
                .willThrow(new AnalysisException("quota exceeded", null))
                .willReturn(List.of());

        Capture failed = submit();
        assertThat(failed.status()).isEqualTo(CaptureStatus.FAILED);

        assertThat(service.retryAnalysis(USER, failed.id()).status()).isEqualTo(CaptureStatus.ANALYZED);
        assertThatThrownBy(() -> service.retryAnalysis(USER, failed.id()))
                .isInstanceOf(InvalidTransitionException.class);
    }

    @Test
    void createsTheEngagementWithTheIdOfTheSuggestion() {
        Capture capture = submit();
        UUID suggestion = capture.suggestions().getFirst().id();

        service.accept(USER, capture.id(), suggestion, "Submit the final report", DEADLINE, Priority.HIGH);

        verify(engagements).create(suggestion, "Submit the final report", DEADLINE, Priority.HIGH);
    }

    @Test
    void theSuggestionStaysPendingWhenTheEngagementCannotBeCreated() {
        Capture capture = submit();
        UUID suggestion = capture.suggestions().getFirst().id();
        willThrow(new TaskServiceException(null)).given(engagements).create(any(), any(), any(), any());

        assertThatThrownBy(() -> service.accept(USER, capture.id(), suggestion, "Title", DEADLINE, Priority.LOW))
                .isInstanceOf(TaskServiceException.class);

        assertThat(service.get(USER, capture.id()).suggestions().getFirst().status())
                .isEqualTo(SuggestionStatus.PENDING);
    }

    @Test
    void createsNothingForARejectedOrUnknownSuggestion() {
        Capture capture = submit();
        UUID suggestion = capture.suggestions().getFirst().id();
        service.reject(USER, capture.id(), suggestion);

        assertThatThrownBy(() -> service.accept(USER, capture.id(), suggestion, "Title", DEADLINE, Priority.LOW))
                .isInstanceOf(InvalidTransitionException.class);
        assertThatThrownBy(() -> service.accept(USER, capture.id(), UUID.randomUUID(), "Title", DEADLINE, Priority.LOW))
                .isInstanceOf(NotFoundException.class);
        verify(engagements, never()).create(any(), any(), any(), any());
    }

    private Capture submit() {
        return service.submit(USER, "message", CaptureSource.CHAT, TUNIS);
    }

    private static class InMemoryRepository implements CaptureRepository {

        private final Map<UUID, Capture> store = new HashMap<>();

        @Override
        public Capture save(Capture capture) {
            store.put(capture.id(), capture);
            return capture;
        }

        @Override
        public Optional<Capture> find(UUID id, String ownerId) {
            return Optional.ofNullable(store.get(id)).filter(capture -> capture.ownerId().equals(ownerId));
        }

        @Override
        public Optional<Capture> findForUpdate(UUID id, String ownerId) {
            return find(id, ownerId);
        }

        @Override
        public PageResult<Capture> findAll(String ownerId, int page, int size) {
            return new PageResult<>(List.copyOf(store.values()), page, size, store.size());
        }

        @Override
        public boolean delete(UUID id, String ownerId) {
            return store.remove(id) != null;
        }
    }
}
