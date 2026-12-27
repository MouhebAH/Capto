package com.capto.capture.domain;

import java.text.Normalizer;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Two tasks are considered the same when they are due within a day of each other and share most of their words. */
public final class DuplicateDetector {

    private static final Duration MAX_GAP = Duration.ofDays(1);
    private static final double MIN_SIMILARITY = 0.5;

    private DuplicateDetector() {
    }

    public static Optional<UUID> find(String title, Instant dueAt, List<ExistingEngagement> existing) {
        if (dueAt == null) {
            return Optional.empty();
        }
        Set<String> words = words(title);
        return existing.stream()
                .filter(engagement -> Duration.between(engagement.dueAt(), dueAt).abs().compareTo(MAX_GAP) <= 0)
                .filter(engagement -> similarity(words, words(engagement.title())) >= MIN_SIMILARITY)
                .map(ExistingEngagement::id)
                .findFirst();
    }

    /** Shared words divided by all words. */
    private static double similarity(Set<String> first, Set<String> second) {
        Set<String> shared = new HashSet<>(first);
        shared.retainAll(second);
        Set<String> all = new HashSet<>(first);
        all.addAll(second);
        return all.isEmpty() ? 0 : (double) shared.size() / all.size();
    }

    private static Set<String> words(String title) {
        String withoutAccents = Normalizer.normalize(title, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return Arrays.stream(withoutAccents.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+"))
                .filter(word -> !word.isEmpty())
                .collect(Collectors.toSet());
    }
}
