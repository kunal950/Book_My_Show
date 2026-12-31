package com.bookmyshow.booking_service.client;

import com.bookmyshow.booking_service.dto.ShowDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "movie-service", url = "${movie.service.url}")
public interface MovieClient {

    @GetMapping("/api/v1/movies/show/{showId}")
    ShowDto getShow(@PathVariable Long showId);

}
