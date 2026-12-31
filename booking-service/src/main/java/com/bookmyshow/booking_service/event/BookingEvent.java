package com.bookmyshow.booking_service.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class BookingEvent {
    private Long bookingId;
    private Long userId;
    private String userEmail;
    private String movieTitle;
    private String theatreName;
    private String showTime;
    private String seats;
    private BigDecimal amount;
    private String status;
    private String reason;
}
