package com.bookmyshow.seatservice.dto;

import com.bookmyshow.seatservice.entity.SeatStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SeatResponse {

    private String seatNumber;
    private SeatStatus status;
    private boolean selectedByMe;
    private long holdRemainingMs;
}
