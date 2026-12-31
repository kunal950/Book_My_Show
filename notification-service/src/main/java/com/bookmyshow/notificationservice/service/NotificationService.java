package com.bookmyshow.notificationservice.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final ObjectMapper objectMapper;
    private final EmailService emailService;

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Registration(String name, String email) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Booking(Long bookingId, String userEmail, String movieTitle, String theatreName,
                           String showTime, String seats, BigDecimal amount, String reason) {}

    @KafkaListener(topics = "user.registered")
    public void consumeUserRegistered(String payload) {
        Registration user = objectMapper.readValue(payload, Registration.class);
        emailService.sendEmail(user.email(), "Welcome to BookMyShow!", """
                Hi %s,

                Your BookMyShow account is ready. You can now browse movies and book your seats.

                Happy watching!
                Team BookMyShow
                """.formatted(user.name()));
    }

    @KafkaListener(topics = "booking.confirmed")
    public void consumeBookingConfirmed(String payload) {
        Booking booking = objectMapper.readValue(payload, Booking.class);
        emailService.sendEmail(booking.userEmail(), "Booking confirmed - " + booking.movieTitle(), """
                Your booking is confirmed!

                Booking ID: %s
                Movie: %s
                Theatre: %s
                Show time: %s
                Seats: %s
                Amount: ₹%s

                Enjoy the movie!
                Team BookMyShow
                """.formatted(booking.bookingId(), booking.movieTitle(), booking.theatreName(),
                        booking.showTime(), booking.seats(), booking.amount()));
    }

    @KafkaListener(topics = "booking.failed")
    public void consumeBookingFailed(String payload) {
        Booking booking = objectMapper.readValue(payload, Booking.class);
        emailService.sendEmail(booking.userEmail(), "Booking failed - " + booking.movieTitle(), """
                Your booking could not be completed.

                Booking ID: %s
                Movie: %s
                Reason: %s

                Team BookMyShow
                """.formatted(booking.bookingId(), booking.movieTitle(), booking.reason()));
    }
}
