package com.bookmyshow.ai.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;
import java.util.Map;

@FeignClient(name = "seat-client", url = "${seat-service.url}")
public interface SeatClient {

    // Seat: seatNumber, status (AVAILABLE / HELD / BOOKED)
    @GetMapping("/api/v1/seats/show/{showId}")
    List<Map<String, Object>> getSeats(@PathVariable("showId") Long showId);
}
