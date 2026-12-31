package com.bookmyshow.booking_service.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ShowDto {
    private Long showId;
    private String movieTitle;
    private String theatreName;
    private String city;
    private String showTime;
    private BigDecimal price;
}
