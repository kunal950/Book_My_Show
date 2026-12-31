package com.bookmyshow.booking_service.client;

import com.bookmyshow.booking_service.dto.SeatRequest;
import jakarta.validation.Valid;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "seat-service", url = "${seat.service.url}")
public interface SeatClient {

    @PostMapping("/api/v1/seats/internal/hold")
    void hold(@Valid @RequestBody SeatRequest request);

    @PostMapping("/api/v1/seats/internal/confirm")
    void confirm(@RequestBody SeatRequest request);

    @PostMapping("/api/v1/seats/internal/release")
    void release(@RequestBody SeatRequest request);

}
