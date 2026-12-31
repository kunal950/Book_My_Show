package com.bookmyshow.seatservice.controller;

import com.bookmyshow.seatservice.dto.SeatRequest;
import com.bookmyshow.seatservice.dto.SeatResponse;
import com.bookmyshow.seatservice.service.SeatService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/seats")
@RequiredArgsConstructor
public class SeatController {

    private final SeatService seatService;

    @GetMapping("/show/{showId}")
    public List<SeatResponse> getSeats(@PathVariable Long showId){
        return seatService.getSeats(showId, null);
    }

    @GetMapping("/selection/{showId}")
    public List<SeatResponse> selection(@PathVariable Long showId,
                                        @RequestHeader("X-User-Id") Long userId) {
        return seatService.getSeats(showId, userId);
    }

    @PutMapping("/selection/{showId}/{seatNumber}")
    public void select(@PathVariable Long showId, @PathVariable String seatNumber,
                       @RequestHeader("X-User-Id") Long userId) {
        seatService.select(showId, seatNumber, userId);
    }

    @DeleteMapping("/selection/{showId}/{seatNumber}")
    public void deselect(@PathVariable Long showId, @PathVariable String seatNumber,
                         @RequestHeader("X-User-Id") Long userId) {
        seatService.deselect(showId, seatNumber, userId);
    }

    @PostMapping("/internal/hold")
    public ResponseEntity<Void> hold(@Valid @RequestBody SeatRequest request){
        seatService.holdSeats(request);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/internal/confirm")
    public ResponseEntity<Void> confirm(@Valid @RequestBody SeatRequest request){
        seatService.confirmSeats(request);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/internal/release")
    public ResponseEntity<Void> release(@Valid @RequestBody SeatRequest request){
        seatService.releaseSeats(request);
        return ResponseEntity.ok().build();
    }
}
