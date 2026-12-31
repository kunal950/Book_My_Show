package com.bookmyshow.notificationservice.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class NotificationService {

    private final ObjectMapper objectMapper;

    @KafkaListener(topics = "user.registered")
    public void consumeUserRegistered(
            @Payload String payload){

        try{
            Map<String, Object> event =
                    objectMapper.readValue(payload, Map.class);

            String userId = String.valueOf(event.get("userId"));
            String name =  (String) event.get("name");
            String email = (String) event.get("email");

            sendNotification(
                    userId,
                    "Welcome to BokkMyShow!",
                    String.format("Welcome %s! Your account has been successfully registered. Email: %s",
                            name, email));
        }
        catch (Exception e){
            log.error("Error processing user registration event: {}", e.getMessage(), e);
        }
    }

    @KafkaListener(topics = "booking.confirmed")
    public void consumeBookingConfirmed(
            @Payload Map<String, Object> payload){

        try{
            String userId = String.valueOf(payload.get("userId"));
            String bookingId =  String.valueOf(payload.get("bookingId"));
            String movieTitle = (String) payload.get("movieTitle");
            String theatreName = (String) payload.get("theatreName");
            String seats = (String) payload.get("seats");
            String amount = (String) payload.get("amount");

            sendNotification(userId,
                    "Booking Confirmed",
                    String.format(
                            "Your booking for %s at %s is confirmed. Seats: %s, Amount: %s,Booking Id: %s",
                            movieTitle, theatreName, seats, amount, bookingId
                    ));
        }
        catch (Exception e){
            log.error("Error processing booking confirmation event: {}",
                    e.getMessage());
        }
    }


    @KafkaListener(topics = "booking.failed")
    public void consumeBookingFailed(
            @Payload Map<String, Object> payload){

        try{
            String userId = String.valueOf(payload.get("userId"));
            String bookingId =  String.valueOf(payload.get("bookingId"));
            String movieTitle = (String) payload.get("movieTitle");
            String reason = (String) payload.get("reason");

            sendNotification(userId,
                    "Booking Failed",
                    String.format(
                            "Your booking for %s could not be completed. Reason: %s. Booking Id: %s",
                            movieTitle, reason, bookingId
                    ));
        }
        catch (Exception e){
            log.error("Error processing booking failure event: {}",
                    e.getMessage());
        }
    }

    private void sendNotification(String userId, String title, String messsage){

        log.info("----------------------------------");
        log.info("To User: {}", userId);
        log.info("Title: {}", title);
        log.info("Message: {}", messsage);
        log.info("----------------------------------");
    }























}
