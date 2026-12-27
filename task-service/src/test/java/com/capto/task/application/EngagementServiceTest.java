package com.capto.task.application;

import com.capto.task.domain.Engagement;
import com.capto.task.domain.EngagementStatus;
import com.capto.task.domain.Priority;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EngagementServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
    private static final Instant DEADLINE = Instant.parse("2026-12-31T22:59:00Z");

    private final InMemoryRepository repository = new InMemoryRepository();
    private final EngagementService service =
            new EngagementService(repository, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void storesTheNewEngagementWithItsCreationDate() {
        Engagement created = service.create(UUID.randomUUID(), "Submit the report", DEADLINE, Priority.HIGH);

        assertThat(created.createdAt()).isEqualTo(NOW);
        assertThat(repository.findById(created.id())).contains(created);
    }

    @Test
    void creatingTheSameIdAgainKeepsTheFirstEngagement() {
        Engagement first = service.create(UUID.randomUUID(), "Submit the report", DEADLINE, Priority.HIGH);
        service.complete(first.id());

        Engagement retried = service.create(first.id(), "Submit the report", DEADLINE, Priority.HIGH);

        assertThat(retried.status()).isEqualTo(EngagementStatus.DONE);
        assertThat(repository.store).hasSize(1);
    }

    @Test
    void storesTheCompletion() {
        UUID id = service.create(UUID.randomUUID(), "Submit the report", DEADLINE, Priority.HIGH).id();

        service.complete(id);

        assertThat(service.get(id).status()).isEqualTo(EngagementStatus.DONE);
        assertThat(service.get(id).completedAt()).isEqualTo(NOW);
    }

    @Test
    void failsOnAnUnknownEngagement() {
        UUID unknown = UUID.randomUUID();

        assertThatThrownBy(() -> service.get(unknown)).isInstanceOf(EngagementNotFoundException.class);
        assertThatThrownBy(() -> service.complete(unknown)).isInstanceOf(EngagementNotFoundException.class);
        assertThatThrownBy(() -> service.delete(unknown)).isInstanceOf(EngagementNotFoundException.class);
    }

    private static class InMemoryRepository implements EngagementRepository {

        private final Map<UUID, Engagement> store = new HashMap<>();

        @Override
        public Engagement save(Engagement engagement) {
            store.put(engagement.id(), engagement);
            return engagement;
        }

        @Override
        public Optional<Engagement> findById(UUID id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public PageResult<Engagement> findAll(EngagementStatus status, int page, int size) {
            return new PageResult<>(List.copyOf(store.values()), page, size, store.size());
        }

        @Override
        public boolean deleteById(UUID id) {
            return store.remove(id) != null;
        }
    }
}
