package com.capto.reminder.infrastructure.scheduling;

import com.capto.reminder.application.ReminderService;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@EnableScheduling
class ReminderScheduler {

    private final ReminderService service;

    ReminderScheduler(ReminderService service) {
        this.service = service;
    }

    @Scheduled(fixedDelayString = "${capto.reminders.check-interval}")
    void sendDueReminders() {
        while (service.sendNextDue()) {
            // Each call sends the reminder of one engagement.
        }
    }
}
