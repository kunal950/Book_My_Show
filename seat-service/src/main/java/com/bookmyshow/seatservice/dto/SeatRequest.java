package com.bookmyshow.seatservice.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SeatRequest {

    @NotNull(message = "ShowID is required")
    private Long showId;

    @NotEmpty(message = "Select at least one seat")
    @Size(max = 10, message = "You can select at most 10 seats at a time")
    private List<String> seatNumbers;

    @NotNull(message = "userId is required")
    private Long userId;

    private String holdId;

}
