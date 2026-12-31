package com.bookmyshow.seatservice.websocket;

import com.bookmyshow.seatservice.event.SeatChangedEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
public class SeatWebSocketHandler extends TextWebSocketHandler {

    private final Map<String, Set<WebSocketSession>> sessions = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public void afterConnectionEstablished(WebSocketSession session){
        String showId = extractShowId(session);
        if(showId != null){
            sessions.computeIfAbsent(showId, k-> ConcurrentHashMap.newKeySet()).add(session);
            log.info("WebSocket connected for show {}, total: {}", showId, sessions.get(showId).size());
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onSeatChanged(SeatChangedEvent event){

        String showId = String.valueOf(event.getShowId());
        Set<WebSocketSession> set = sessions.get(showId);

        if(set == null || set.isEmpty()) return;

        try{
            Map<String, Object> payload = Map.of(
                    "type", "SEAT_UPDATE",
                    "showId", event.getShowId(),
                    "seatNumber", event.getSeatNumber(),
                    "status", event.getStatus()
            );

            String json = objectMapper.writeValueAsString(payload);
            TextMessage message = new TextMessage(json);

            for (WebSocketSession session : set){
                if(session.isOpen()){
                    try{
                        session.sendMessage(message);
                    }
                    catch (Exception e){
                        log.error("Failed to send WebSocket message", e);
                    }
                }
            }

            log.info("Broadcast seat update: show={}, seat={}, status={}",
                    event.getShowId(), event.getSeatNumber(), event.getStatus());
        }
        catch (Exception e){
            log.error("Error broadcasting seat change", e);
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status){
        String showId = extractShowId(session);

        if(showId != null){
            Set<WebSocketSession> set = sessions.get(showId);
            if(set != null){
                set.remove(session);
                if(set.isEmpty()) sessions.remove(showId);
            }
        }
        log.info("WebSocket disconnected for show: {}", showId);
    }

    private String extractShowId(WebSocketSession session){
        URI uri = session.getUri();
        if(uri == null) return null;

        String path = uri.getPath();

        // /ws/seats/{showId}
        String [] parts = path.split("/");
        return parts.length >= 4 ? parts[3] : null;

    }
}
