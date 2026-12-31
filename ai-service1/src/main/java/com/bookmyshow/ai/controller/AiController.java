package com.bookmyshow.ai.controller;

import com.bookmyshow.ai.service.AiService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiService aiService;

    // X-User-Id is added by the API Gateway after it validates the JWT
    @PostMapping("/chat")
    public ResponseEntity<Map<String, String>> chat(
            @RequestBody Map<String, String> request,
            @RequestHeader("X-User-Id") Long userId) {

        String userMessage = request.get("message");
        if (userMessage == null || userMessage.isBlank()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("error", "message is required"));
        }
        return ResponseEntity.ok(Map.of("response", aiService.chat(userMessage, userId)));
    }
}
