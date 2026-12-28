package com.capto.reminder.application;

public class ReminderNotSentException extends RuntimeException {

    public ReminderNotSentException(Throwable cause) {
        super("The mail server did not accept the reminder", cause);
    }
}
