package com.capto.task.application;

import com.capto.task.domain.Engagement;
import com.capto.task.domain.EngagementStatus;
import com.capto.task.domain.Priority;
import com.capto.task.domain.Punctuality;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.Mockito;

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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class EngagementServiceTest {

    private static final User USER = new User("mouheb", "mouheb@capto.test");
    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
    private static final Instant DEADLINE = Instant.parse("2026-12-31T22:59:00Z");

    private final InMemoryRepository repository = new InMemoryRepository();
    private final EngagementEvents events = Mockito.mock();
    private final EngagementService service =
            new EngagementService(repository, events, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void storesTheNewEngagementWithItsCreationDate() {
        Engagement created = service.create(USER, UUID.randomUUID(), "Submit the report", DEADLINE, Priority.HIGH);

        assertThat(created.createdAt()).isEqualTo(NOW);
        assertThat(repository.find(created.id(), USER.id())).contains(created);
    }

    @Test
    void creatingTheSameIdAgainKeepsTheFirstEngagement() {
        Engagement first = service.create(USER, UUID.randomUUID(), "Submit the report", DEADLINE, Priority.HIGH);
        service.complete(USER.id(), first.id());

        Engagement retried = service.create(USER, first.id(), "Submit the report", DEADLINE, Priority.HIGH);

        assertThat(retried.status()).isEqualTo(EngagementStatus.DONE);
        assertThat(repository.store).hasSize(1);
        verify(events, times(1)).confirmed(any(), any());
    }

    @Test
    void storesTheCompletion() {
        UUID id = service.create(USER, UUID.randomUUID(), "Submit the report", DEADLINE, Priority.HIGH).id();

        service.complete(USER.id(), id);

        assertThat(service.get(USER.id(), id).status()).isEqualTo(EngagementStatus.DONE);
        assertThat(service.get(USER.id(), id).completedAt()).isEqualTo(NOW);
    }

    @Test
    void announcesEveryChangeThatMattersForReminders() {
        Engagement created = service.create(USER, UUID.randomUUID(), "Submit the report", DEADLINE, Priority.HIGH);
        Engagement edited = service.edit(USER, created.id(), "Submit it", DEADLINE.minusSeconds(60), Priority.HIGH);
        service.complete(USER.id(), created.id());
        Engagement reopened = service.reopen(USER, created.id());
        service.delete(USER.id(), created.id());

        InOrder order = Mockito.inOrder(events);
        order.verify(events).confirmed(created, USER);
        order.verify(events).confirmed(edited, USER);
        order.verify(events).closed(created.id());
        order.verify(events).confirmed(reopened, USER);
        order.verify(events).closed(created.id());
    }

    @Test
    void failsOnAnUnknownEngagement() {
        UUID unknown = UUID.randomUUID();

        assertThatThrownBy(() -> service.get(USER.id(), unknown))
                .isInstanceOf(EngagementNotFoundException.class);
        assertThatThrownBy(() -> service.complete(USER.id(), unknown))
                .isInstanceOf(EngagementNotFoundException.class);
        assertThatThrownBy(() -> service.delete(USER.id(), unknown))
                .isInstanceOf(EngagementNotFoundException.class);
        verifyNoInteractions(events);
    }

    private static class InMemoryRepository implements EngagementRepository {

        private final Map<UUID, Engagement> store = new HashMap<>();

        @Override
        public Engagement add(Engagement engagement) {
            store.put(engagement.id(), engagement);
            return engagement;
        }

        @Override
        public Engagement update(Engagement engagement) {
            return add(engagement);
        }

        @Override
        public Optional<Engagement> find(UUID id, String ownerId) {
            return Optional.ofNullable(store.get(id)).filter(engagement -> engagement.ownerId().equals(ownerId));
        }

        @Override
        public PageResult<Engagement> findAll(String ownerId, EngagementStatus status, int page, int size) {
            return new PageResult<>(List.copyOf(store.values()), page, size, store.size());
        }

        @Override
        public Punctuality measurePunctuality(String ownerId, Instant now) {
            throw new UnsupportedOperationException("Checked against PostgreSQL");
        }

        @Override
        public boolean delete(UUID id, String ownerId) {
            return store.remove(id) != null;
        }
    }
}
