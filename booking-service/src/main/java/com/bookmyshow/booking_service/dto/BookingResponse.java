package com.bookmyshow.booking_service.dto;

import com.bookmyshow.booking_service.entity.BookingStatus;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class BookingResponse {

    private Long bookingId;
    private Long showId;
    private String showTime;
    private String movieTitle;
    private String theatreName;
    private String seats;
    private BigDecimal amount;
    private String status;
    private String paymentOrderId;
    private String paymentMode;
    private String paymentGatewayKeyId;
    private Long paymentRemainingMs;
    private String failureReason;
    private String createdAt;

}
