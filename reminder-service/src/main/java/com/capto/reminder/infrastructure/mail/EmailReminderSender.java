package com.capto.reminder.infrastructure.mail;

import com.capto.reminder.application.ReminderNotSentException;
import com.capto.reminder.application.ReminderProperties;
import com.capto.reminder.application.ReminderSender;
import org.springframework.mail.MailException;
import org.springframework.mail.MailSender;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Component
class EmailReminderSender implements ReminderSender {

    private static final DateTimeFormatter DEADLINE =
            DateTimeFormatter.ofPattern("EEEE d MMMM yyyy 'at' HH:mm", Locale.ENGLISH);

    private final MailSender mail;
    private final ReminderProperties properties;

    EmailReminderSender(MailSender mail, ReminderProperties properties) {
        this.mail = mail;
        this.properties = properties;
    }

    @Override
    public void send(String recipient, String title, Instant dueAt) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.sender());
        message.setTo(recipient);
        // A line break in a subject would let the title add its own headers to the email.
        message.setSubject("Reminder: " + title.replaceAll("\\p{Cntrl}+", " "));
        message.setText("""
                %s

                Due on %s.

                You receive this email because you added this task to Capto.
                """.formatted(title, DEADLINE.format(dueAt.atZone(properties.timeZone()))));
        try {
            mail.send(message);
        } catch (MailException exception) {
            throw new ReminderNotSentException(exception);
        }
    }
}
