package com.capto.reminder.application;

import java.time.Instant;

public interface ReminderSender {

    /** @throws ReminderNotSentException when the reminder should be tried again later */
    void send(String recipient, String title, Instant dueAt);
}
