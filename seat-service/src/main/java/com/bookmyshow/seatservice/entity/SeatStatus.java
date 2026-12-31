package com.bookmyshow.seatservice.entity;

public enum SeatStatus {

    AVAILABLE,
    HELD,     // Only exist in Redis
    BOOKED
}
