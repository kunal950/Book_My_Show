package com.bookmyshow.booking_service.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SeatRequest {

    private Long showId;
    private List<String> seatNumbers;
    private Long userId;
    private String holdId;

}
