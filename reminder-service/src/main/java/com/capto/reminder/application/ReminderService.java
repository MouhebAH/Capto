package com.capto.reminder.application;

import com.capto.reminder.domain.Owner;
import com.capto.reminder.domain.RappelStatus;
import com.capto.reminder.domain.TrackedEngagement;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional
public class ReminderService {

    private static final Logger log = LoggerFactory.getLogger(ReminderService.class);

    private final TrackedEngagementRepository engagements;
    private final ReminderSender sender;
    private final ReminderProperties properties;
    private final Clock clock;

    public ReminderService(TrackedEngagementRepository engagements, ReminderSender sender,
            ReminderProperties properties, Clock clock) {
        this.engagements = engagements;
        this.sender = sender;
        this.properties = properties;
        this.clock = clock;
    }

    public void engagementConfirmed(UUID engagementId, Owner owner, String title, Instant dueAt, long revision) {
        engagements.save(find(engagementId)
                .confirmed(owner, title, dueAt, revision, properties.before(), clock.instant()));
    }

    /** Saved even for an unknown engagement, so that an older confirmation arriving later is ignored. */
    public void engagementClosed(UUID engagementId, long revision) {
        engagements.save(find(engagementId).closed(revision));
    }

    @Transactional(readOnly = true)
    public PageResult<PlannedReminder> list(String ownerId, RappelStatus status, int page, int size) {
        return engagements.findReminders(ownerId, status, page, size);
    }

    /**
     * Handles one engagement per transaction, so a failure does not undo the reminders already sent.
     * The engagement stays locked while the email is sent: it cannot be completed or reminded twice meanwhile.
     *
     * @return false when nothing is left to send
     */
    public boolean sendNextDue() {
        Instant now = clock.instant();
        Optional<TrackedEngagement> due = engagements.findNextDueForUpdate(now);
        due.ifPresent(engagement -> {
            if (engagement.hasDueRappel(now)) {
                engagements.save(remind(engagement, now));
            }
        });
        return due.isPresent();
    }

    private TrackedEngagement remind(TrackedEngagement engagement, Instant now) {
        if (engagement.isOverdue(now)) {
            log.warn("The deadline of engagement {} passed before its reminder was sent", engagement.engagementId());
            return engagement.missed(now);
        }
        try {
            sender.send(engagement.owner().email(), engagement.title(), engagement.dueAt());
            return engagement.reminded(now);
        } catch (ReminderNotSentException exception) {
            log.warn("Reminder of engagement {} postponed", engagement.engagementId(), exception);
            return engagement.postponed(now, properties.retryDelay());
        }
    }

    private TrackedEngagement find(UUID engagementId) {
        return engagements.findForUpdate(engagementId).orElseGet(() -> TrackedEngagement.unknown(engagementId));
    }
}
