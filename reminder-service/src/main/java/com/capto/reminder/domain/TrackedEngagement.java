package com.capto.reminder.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/**
 * What reminder-service knows of an engagement of task-service, with its reminders.
 *
 * @param owner    null, like the title and the deadline, until the engagement is confirmed
 * @param open     false once the engagement is completed or deleted
 * @param revision number of the last event applied. RabbitMQ can deliver an event twice or late,
 *                 so an event that is not newer is ignored.
 */
public record TrackedEngagement(
        UUID engagementId,
        Owner owner,
        String title,
        Instant dueAt,
        boolean open,
        long revision,
        List<Rappel> rappels) {

    public TrackedEngagement {
        rappels = List.copyOf(rappels);
    }

    public static TrackedEngagement unknown(UUID engagementId) {
        return new TrackedEngagement(engagementId, null, null, null, false, -1, List.of());
    }

    /**
     * Plans one reminder for each delay before the deadline, except those whose time has already passed.
     * A new title alone does not change the reminders.
     */
    public TrackedEngagement confirmed(Owner newOwner, String newTitle, Instant newDueAt, long newRevision,
            List<Duration> delays, Instant now) {
        if (newRevision <= revision) {
            return this;
        }
        if (open && newDueAt.equals(dueAt)) {
            return new TrackedEngagement(engagementId, newOwner, newTitle, dueAt, true, newRevision, rappels);
        }
        List<Rappel> updated = new ArrayList<>(close(Rappel::isPlanned, RappelStatus.CANCELLED));
        delays.stream()
                .map(newDueAt::minus)
                .filter(sendAt -> sendAt.isAfter(now))
                .sorted()
                .map(Rappel::plan)
                .forEach(updated::add);
        return new TrackedEngagement(engagementId, newOwner, newTitle, newDueAt, true, newRevision, updated);
    }

    public TrackedEngagement closed(long newRevision) {
        if (newRevision <= revision) {
            return this;
        }
        return new TrackedEngagement(engagementId, owner, title, dueAt, false, newRevision,
                close(Rappel::isPlanned, RappelStatus.CANCELLED));
    }

    public boolean hasDueRappel(Instant now) {
        return rappels.stream().anyMatch(rappel -> rappel.isDue(now));
    }

    public boolean isOverdue(Instant now) {
        return !dueAt.isAfter(now);
    }

    /** One email is enough when several reminders are due, for example after the service was stopped. */
    public TrackedEngagement reminded(Instant now) {
        return withRappels(change(rappel -> rappel.isDue(now), rappel -> rappel.sent(now)));
    }

    public TrackedEngagement postponed(Instant now, Duration delay) {
        return withRappels(change(rappel -> rappel.isDue(now), rappel -> rappel.postponed(now.plus(delay))));
    }

    public TrackedEngagement missed(Instant now) {
        return withRappels(close(rappel -> rappel.isDue(now), RappelStatus.MISSED));
    }

    private List<Rappel> close(Predicate<Rappel> filter, RappelStatus status) {
        return change(filter, rappel -> rappel.closed(status));
    }

    private List<Rappel> change(Predicate<Rappel> filter, UnaryOperator<Rappel> change) {
        return rappels.stream().map(rappel -> filter.test(rappel) ? change.apply(rappel) : rappel).toList();
    }

    private TrackedEngagement withRappels(List<Rappel> updated) {
        return new TrackedEngagement(engagementId, owner, title, dueAt, open, revision, updated);
    }
}
