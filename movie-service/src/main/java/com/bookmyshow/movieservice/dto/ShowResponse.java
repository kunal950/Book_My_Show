package com.bookmyshow.movieservice.dto;

import jakarta.persistence.Column;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ShowResponse implements java.io.Serializable{

    private Long showId;
    private Long movieId;
    private String movieTitle;
    private String genre;
    private String theatreName;
    private String city;
    private String theatreLocality;
    private String theatreAddress;
    private String showTime;
    private BigDecimal price;

}
