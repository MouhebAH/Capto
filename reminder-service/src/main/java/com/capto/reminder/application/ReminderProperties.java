package com.capto.reminder.application;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.time.ZoneId;
import java.util.List;

/**
 * @param before     how long before the deadline each reminder is sent
 * @param retryDelay time to wait after the mail server refused an email
 * @param timeZone   zone used to write the deadline in the email
 */
@Validated
@ConfigurationProperties("capto.reminders")
public record ReminderProperties(
        @NotEmpty List<Duration> before,
        @NotNull Duration retryDelay,
        @NotNull ZoneId timeZone,
        @NotBlank @Email String recipient,
        @NotBlank @Email String sender) {
}
