package com.bookmyshow.booking_service.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "bookings")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;
    private String userEmail;

    private Long showId;
    private String showTime;

    private String movieTitle;

    private String theatreName;

    private String seats;
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    private BookingStatus status;

    private String paymentOrderId;
    private String paymentGatewayKeyId;
    private String holdId;
    private String paymentId;
    private String failureReason;

    private LocalDateTime createdAt;

    @PrePersist
    void onCreate(){
        this.createdAt = LocalDateTime.now();
    }

}
