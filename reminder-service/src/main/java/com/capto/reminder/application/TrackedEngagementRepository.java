package com.capto.reminder.application;

import com.capto.reminder.domain.RappelStatus;
import com.capto.reminder.domain.TrackedEngagement;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** The two "ForUpdate" methods make concurrent changes to the same engagement wait for the transaction to end. */
public interface TrackedEngagementRepository {

    Optional<TrackedEngagement> findForUpdate(UUID engagementId);

    /** An engagement with a planned reminder whose time has come. */
    Optional<TrackedEngagement> findNextDueForUpdate(Instant now);

    void save(TrackedEngagement engagement);

    /** Earliest first. A null status returns every reminder. */
    PageResult<PlannedReminder> findReminders(RappelStatus status, int page, int size);
}
