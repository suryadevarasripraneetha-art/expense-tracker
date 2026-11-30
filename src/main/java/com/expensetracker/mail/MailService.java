package com.expensetracker.mail;

import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

/**
 * Sends emails in the background.
 * <p>
 * {@code @Async}: the caller returns immediately; talking to the SMTP server
 * (slow, may fail) happens on another thread. Failures are logged, never thrown
 * back: a mail outage must not break signup or saving an expense.
 */
@Slf4j
@Service
public class MailService {

    private final JavaMailSender mailSender;
    private final AppMailProperties properties;

    public MailService(JavaMailSender mailSender, AppMailProperties properties) {
        this.mailSender = mailSender;
        this.properties = properties;
    }

    @Async
    public void send(EmailMessage email) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            // multipart = true: the email contains both a text and an HTML version.
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(properties.from());
            helper.setTo(email.to());
            helper.setSubject(email.subject());
            helper.setText(email.text(), email.html());
            mailSender.send(message);
            log.info("Sent email '{}' to {}", email.subject(), email.to());
        } catch (Exception e) {
            log.warn("Could not send email '{}' to {}: {}", email.subject(), email.to(), e.getMessage());
        }
    }
}
