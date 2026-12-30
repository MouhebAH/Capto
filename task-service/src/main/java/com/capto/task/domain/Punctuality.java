package com.capto.task.domain;

/**
 * Whether the deadlines are met. An open engagement counts only once its deadline has passed.
 *
 * @param settled engagements completed, or still open after their deadline
 * @param onTime  those completed before their deadline
 */
public record Punctuality(long settled, long onTime) {
}
