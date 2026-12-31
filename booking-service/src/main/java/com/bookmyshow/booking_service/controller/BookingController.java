package com.bookmyshow.booking_service.controller;

import com.bookmyshow.booking_service.dto.BookingResponse;
import com.bookmyshow.booking_service.dto.ConfirmBookingRequest;
import com.bookmyshow.booking_service.dto.CreateBookingRequest;
import com.bookmyshow.booking_service.service.BookingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/bookings")
@RequiredArgsConstructor
public class BookingController {

    private final BookingService bookingService;

    @PostMapping
    public ResponseEntity<BookingResponse> create(
            @Valid @RequestBody CreateBookingRequest request,
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader(value = "X-User-Email", required = false) String email){

        return ResponseEntity.status(HttpStatus.CREATED).body(bookingService.createBooking(
                userId, email, request
        ));
    }

    @PostMapping("/{id}/confirm")
    public BookingResponse confirm(
            @RequestHeader("X-User-Id") Long userId,
            @PathVariable Long id,
            @Valid @RequestBody ConfirmBookingRequest request){

        return bookingService.confirmBooking(userId, id, request);
    }

    @PostMapping("/{id}/cancel")
    public BookingResponse cancel(
            @RequestHeader("X-User-Id") Long userId,
            @PathVariable Long id){

        return bookingService.cancelBooking(userId, id);
    }

    @GetMapping("/mybookings")
    public List<BookingResponse> myBookings(
            @RequestHeader("X-User-Id") Long userId){
        return bookingService.myBookings(userId);
    }

    @GetMapping("/{id}")
    public BookingResponse get(
            @RequestHeader("X-User-Id") Long userId,
            @PathVariable Long id){
        return bookingService.getBooking(userId, id);
    }

}
