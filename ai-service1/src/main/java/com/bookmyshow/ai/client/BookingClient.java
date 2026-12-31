package com.bookmyshow.ai.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.Map;

@FeignClient(name = "booking-client", url = "${booking-service.url}")
public interface BookingClient {

    // Body: { showId, seatNumbers }
    // Response: bookingId, status, amount, paymentOrderId, paymentMode ...
    @PostMapping("/api/v1/bookings")
    Map<String, Object> createBooking(@RequestBody Map<String, Object> request,
                                      @RequestHeader("X-User-Id") Long userId);
}
