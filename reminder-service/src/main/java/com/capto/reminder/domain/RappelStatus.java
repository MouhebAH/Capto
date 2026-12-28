package com.capto.reminder.domain;

public enum RappelStatus {
    PLANNED,
    SENT,
    CANCELLED,
    /** The deadline passed before the email could be sent. */
    MISSED
}
