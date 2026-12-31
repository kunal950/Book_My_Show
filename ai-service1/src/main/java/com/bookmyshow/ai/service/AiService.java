package com.bookmyshow.ai.service;

import com.bookmyshow.ai.tools.BookingTools;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.util.Map;

@Slf4j
@Service
public class AiService {

    private final ChatClient chatClient;

    public AiService(ChatClient.Builder chatClientBuilder, BookingTools bookingTools) {
        this.chatClient = chatClientBuilder
                .defaultSystem("""
                        You are a helpful movie booking assistant for BookMyShow.
                        You help users search for movies, find shows, check seat availability, and book tickets.
                        Always be friendly and concise. When the user wants to book, guide them step by step:
                        1. Find the movie they want
                        2. Show available shows/timings
                        3. Show available seats
                        4. Confirm the show and seats with the user, then create the booking
                        Use the tools available to you to fetch real-time data. Never invent movies, shows or seats.
                        Never ask the user for their user ID - it is handled automatically.
                        After creating a booking, tell the user to complete the payment in the app within 5 minutes.
                        """)
                .defaultTools(bookingTools)
                .build();
    }

    public String chat(String userMessage, Long userId) {
        log.info("AI Chat - User {}: {}", userId, userMessage);
        String response = chatClient.prompt()
                .user(userMessage)
                .toolContext(Map.of("userId", userId))
                .call()
                .content();
        log.info("AI Response: {}", response);
        return response;
    }
}
