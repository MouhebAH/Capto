package com.capto.capture.application;

/**
 * Usage figures of one user.
 *
 * @param decided           suggestions accepted or rejected
 * @param acceptedUnchanged suggestions accepted without any correction
 */
public record CaptureStatistics(long messagesThisWeek, long messagesLastWeek, long decided, long acceptedUnchanged) {
}
