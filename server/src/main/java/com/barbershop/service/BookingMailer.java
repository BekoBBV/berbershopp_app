package com.barbershop.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import com.barbershop.dto.BookingDto;
import com.barbershop.service.BookingEmails.Email;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

/**
 * Emails customers their booking confirmation (with the booking code), a reminder the day before
 * (see ReminderJob) and cancellation notices. BookingEmails writes them; every email goes out with
 * an HTML version and a plain-text version, and the mail app shows the one it supports.
 *
 * Sending happens in the background (@Async), so a slow or broken mail server never delays
 * or fails a booking. If no mail server is configured (spring.mail.host is empty), emails
 * are skipped and only logged.
 */
@Component
public class BookingMailer {

    private static final Logger log = LoggerFactory.getLogger(BookingMailer.class);
    /** The site's scissors icon (lucide "scissors", ISC licence), shown in front of the wordmark */
    private static final ClassPathResource SCISSORS = new ClassPathResource("mail/scissors.png");

    private final ObjectProvider<JavaMailSender> sender;
    private final BookingEmails emails;
    private final String from;

    public BookingMailer(ObjectProvider<JavaMailSender> sender, BookingEmails emails, @Value("${app.mail.from}") String from) {
        this.sender = sender;
        this.emails = emails;
        this.from = from;
    }

    @Async
    public void bookingConfirmed(BookingDto booking, String email) {
        send(email, emails.confirmation(booking));
    }

    /**
     * Sends the reminder right away (the reminder job already runs in the background) and returns
     * false if the mail server refused it, so the job can try again later.
     */
    public boolean sendReminder(BookingDto booking, String email) {
        return send(email, emails.reminder(booking));
    }

    @Async
    public void bookingCancelled(BookingDto booking, String email) {
        send(email, emails.cancellation(booking));
    }

    /** @return false only if the mail server failed; "not configured" counts as done (nothing to retry) */
    private boolean send(String to, Email email) {
        JavaMailSender mail = sender.getIfAvailable();
        if (mail == null) {
            log.info("Mail not configured, skipped email \"{}\"", email.subject());
            return true;
        }
        try {
            MimeMessage message = mail.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(from);
            helper.setTo(to);
            helper.setSubject(email.subject());
            helper.setText(email.text(), email.html());
            // The scissors in front of the wordmark travel inside the email, so they show even when
            // a mail app blocks images from websites
            helper.addInline("scissors", SCISSORS, "image/png");
            mail.send(message);
            log.info("Sent email \"{}\"", email.subject());
            return true;
        } catch (MailException | MessagingException e) {
            log.warn("Could not send email \"{}\": {}", email.subject(), e.getMessage());
            return false;
        }
    }
}
