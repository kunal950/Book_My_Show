package com.bookmyshow.booking_service.dto;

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
public class CreateBookingRequest {

    @NotNull(message = "ShowId is required")
    private Long showId;

    @NotEmpty(message = "Select at least one seat")
    @Size(max = 10, message = "You can book at most 10 seats")
    private List<String> seatNumbers;

}
