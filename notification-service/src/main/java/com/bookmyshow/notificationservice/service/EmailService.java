package com.bookmyshow.notificationservice.service;

import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class EmailService {

    private final JavaMailSender mailSender;
    private final String sender;

    public EmailService(JavaMailSender mailSender,
                        @Value("${spring.mail.username}") String username,
                        @Value("${spring.mail.password}") String password) {
        if (username.isBlank() != password.isBlank()) {
            throw new IllegalStateException("Set both MAIL_USERNAME and MAIL_PASSWORD or leave both blank");
        }
        this.mailSender = mailSender;
        this.sender = username.strip();
        log.info("Notification delivery mode: {}", sender.isEmpty() ? "log only" : "SMTP");
    }

    public void sendEmail(String recipient, String subject, String body) {
        if (sender.isEmpty()) {
            log.info("Email disabled. Notification: {}", subject);
            return;
        }
        if (!validRecipient(recipient)) {
            log.warn("Skipping notification with missing or invalid recipient");
            return;
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(sender);
        message.setTo(recipient);
        message.setSubject(subject);
        message.setText(body);
        // Let the Kafka listener container handle transient SMTP failures.
        mailSender.send(message);
        log.info("SMTP server accepted notification: {}", subject);
    }

    private boolean validRecipient(String recipient) {
        if (recipient == null || recipient.isBlank() || recipient.contains("\r") || recipient.contains("\n")) {
            return false;
        }
        try {
            InternetAddress address = new InternetAddress(recipient, true);
            return !address.isGroup() && recipient.equals(address.getAddress());
        } catch (AddressException ex) {
            return false;
        }
    }
}
