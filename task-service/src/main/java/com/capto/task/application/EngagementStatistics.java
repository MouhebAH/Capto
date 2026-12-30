package com.capto.task.application;

/**
 * Usage figures of one user.
 *
 * @param due    engagements completed, or still open after their deadline
 * @param onTime engagements completed before their deadline
 */
public record EngagementStatistics(long due, long onTime) {
}
