package com.bookmyshow.seatservice.event;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SeatChangedEvent {
    private Long showId;
    private String seatNumber;
    private String status;
}
