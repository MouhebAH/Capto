package com.capto.capture.application;

import com.capto.capture.domain.Capture;
import com.capto.capture.domain.CaptureSource;
import com.capto.capture.domain.DuplicateDetector;
import com.capto.capture.domain.ExistingEngagement;
import com.capto.capture.domain.Priority;
import com.capto.capture.domain.Suggestion;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;

@Service
public class CaptureService {

    private static final Logger log = LoggerFactory.getLogger(CaptureService.class);

    private final CaptureRepository captures;
    private final MessageAnalyzer analyzer;
    private final EngagementGateway engagements;
    private final TransactionOperations transaction;
    private final Clock clock;

    public CaptureService(CaptureRepository captures, MessageAnalyzer analyzer, EngagementGateway engagements,
            TransactionOperations transaction, Clock clock) {
        this.captures = captures;
        this.analyzer = analyzer;
        this.engagements = engagements;
        this.transaction = transaction;
        this.clock = clock;
    }

    /** The message is saved before the analysis, so it is not lost when the AI model fails. */
    public Capture submit(String ownerId, String text, CaptureSource source, ZoneId timeZone) {
        return analyze(captures.save(Capture.submit(ownerId, text, source, timeZone, clock.instant())));
    }

    public Capture retryAnalysis(String ownerId, UUID id) {
        Capture capture = get(ownerId, id);
        capture.requireNotAnalyzed();
        return analyze(capture);
    }

    public Capture get(String ownerId, UUID id) {
        return captures.find(id, ownerId).orElseThrow(() -> captureNotFound(id));
    }

    public PageResult<Capture> list(String ownerId, int page, int size) {
        return captures.findAll(ownerId, page, size);
    }

    public void delete(String ownerId, UUID id) {
        if (!captures.delete(id, ownerId)) {
            throw captureNotFound(id);
        }
    }

    /**
     * The engagement takes the id of the suggestion: if saving the capture fails after the call to
     * task-service, accepting again does not create a second engagement.
     */
    public Capture accept(String ownerId, UUID captureId, UUID suggestionId, String title, Instant dueAt,
            Priority priority) {
        return change(captureId, ownerId, capture -> {
            requireSuggestion(capture, suggestionId);
            Capture accepted = capture.accept(suggestionId, title, dueAt, priority);
            engagements.create(suggestionId, title, dueAt, priority);
            return accepted;
        });
    }

    public Capture reject(String ownerId, UUID captureId, UUID suggestionId) {
        return change(captureId, ownerId, capture -> {
            requireSuggestion(capture, suggestionId);
            return capture.reject(suggestionId);
        });
    }

    /** Weeks start on Monday, in the time zone of the user. */
    public CaptureStatistics statistics(String ownerId, ZoneId timeZone) {
        Instant now = clock.instant();
        ZonedDateTime monday = LocalDate.ofInstant(now, timeZone)
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atStartOfDay(timeZone);
        Instant thisWeek = monday.toInstant();
        Instant lastWeek = monday.minusWeeks(1).toInstant();
        return new CaptureStatistics(
                captures.countCreatedBetween(ownerId, thisWeek, now.plusSeconds(1)),
                captures.countCreatedBetween(ownerId, lastWeek, thisWeek),
                captures.countDecidedSuggestions(ownerId),
                captures.countSuggestionsAcceptedUnchanged(ownerId));
    }

    /** Runs outside a transaction: the model can take several seconds to answer. */
    private Capture analyze(Capture capture) {
        List<ExtractedTask> tasks;
        try {
            tasks = analyzer.analyze(capture.text(), capture.createdAt(), capture.timeZone());
        } catch (AnalysisException exception) {
            log.warn("Analysis of capture {} failed: {}", capture.id(), exception.getMessage(), exception.getCause());
            return change(capture.id(), capture.ownerId(), Capture::failed);
        }

        List<ExistingEngagement> existing = List.of();
        boolean duplicatesChecked = true;
        try {
            existing = tasks.isEmpty() ? List.of() : engagements.findOpen();
        } catch (TaskServiceException exception) {
            log.warn("Capture {} analyzed without duplicate check", capture.id(), exception);
            duplicatesChecked = false;
        }

        List<Suggestion> suggestions = suggest(tasks, existing);
        boolean checked = duplicatesChecked;
        return change(capture.id(), capture.ownerId(), current -> current.analyzed(suggestions, checked));
    }

    private static List<Suggestion> suggest(List<ExtractedTask> tasks, List<ExistingEngagement> existing) {
        return tasks.stream()
                .map(task -> Suggestion.of(task.title(), task.dueAt(), task.priority(),
                        DuplicateDetector.find(task.title(), task.dueAt(), existing).orElse(null)))
                .toList();
    }

    private Capture change(UUID id, String ownerId, UnaryOperator<Capture> change) {
        return transaction.execute(status -> {
            Capture current = captures.findForUpdate(id, ownerId).orElseThrow(() -> captureNotFound(id));
            return captures.save(change.apply(current));
        });
    }

    private static void requireSuggestion(Capture capture, UUID suggestionId) {
        if (capture.suggestion(suggestionId).isEmpty()) {
            throw new NotFoundException("Suggestion " + suggestionId + " not found");
        }
    }

    private static NotFoundException captureNotFound(UUID id) {
        return new NotFoundException("Capture " + id + " not found");
    }
}
