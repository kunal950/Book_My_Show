package com.bookmyshow.notificationservice.service;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class NotificationServiceTest {
    private static final String BOOKING = """
            {"bookingId":42,"userId":7,"userEmail":"customer@example.org","movieTitle":"Galaxy",
             "theatreName":"Central","showTime":"2027-01-01T18:00","seats":"A1,A2",
             "amount":500,"reason":"Payment not completed in time"}
            """;

    private final JavaMailSender sender = mock(JavaMailSender.class);
    private final NotificationService notifications = new NotificationService(new JsonMapper(),
            new EmailService(sender, "sender@example.org", "test-password"));

    @Test
    void registrationUsesEmail() {
        notifications.consumeUserRegistered("""
                {"userId":7,"name":"Sam","email":"sam@example.org"}
                """);
        SimpleMailMessage mail = sentTo("sam@example.org");
        assertTrue(mail.getSubject().contains("Welcome"));
        assertTrue(mail.getText().contains("Hi Sam"));
    }

    @Test
    void confirmationIncludesTicketDetails() {
        notifications.consumeBookingConfirmed(BOOKING);
        SimpleMailMessage mail = sentTo("customer@example.org");
        assertEquals("Booking confirmed - Galaxy", mail.getSubject());
        for (String detail : new String[]{"42", "Central", "2027-01-01T18:00", "A1,A2", "₹500"}) {
            assertTrue(mail.getText().contains(detail));
        }
    }

    @Test
    void failureIncludesReason() {
        notifications.consumeBookingFailed(BOOKING);
        SimpleMailMessage mail = sentTo("customer@example.org");
        assertEquals("Booking failed - Galaxy", mail.getSubject());
        assertTrue(mail.getText().contains("Payment not completed in time"));
    }

    @Test
    void noCredentialsMeansLogOnly() {
        new EmailService(sender, "", "").sendEmail("sam@example.org", "Welcome", "Hello");
        verifyNoInteractions(sender);
    }

    @Test
    void incompleteCredentialsFailFast() {
        assertThrows(IllegalStateException.class, () -> new EmailService(sender, "sam@example.org", ""));
    }

    @Test
    void skipsInvalidRecipients() {
        notifications.consumeBookingFailed("{}");
        notifications.consumeBookingFailed("{\"userEmail\":\"null\"}");
        notifications.consumeUserRegistered("{\"email\":\"a@example.org,b@example.org\"}");
        verifyNoInteractions(sender);
    }

    @Test
    void mailFailuresReachKafka() {
        doThrow(new MailSendException("offline")).when(sender).send(any(SimpleMailMessage.class));
        assertThrows(MailSendException.class, () -> notifications.consumeBookingConfirmed(BOOKING));
    }

    private SimpleMailMessage sentTo(String address) {
        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(sender).send(captor.capture());
        SimpleMailMessage mail = captor.getValue();
        assertEquals("sender@example.org", mail.getFrom());
        assertArrayEquals(new String[]{address}, mail.getTo());
        return mail;
    }
}
