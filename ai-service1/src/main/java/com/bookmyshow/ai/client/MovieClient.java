package com.bookmyshow.ai.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;
import java.util.Map;

@FeignClient(name = "movie-client", url = "${movie-service.url}")
public interface MovieClient {

    // Movie: id, title, genre, language, durationMinutes, description
    @GetMapping("/api/v1/movies")
    List<Map<String, Object>> getAllMovies();

    // Show: showId, movieId, movieTitle, theatreName, city, startTime, price ...
    @GetMapping("/api/v1/movies/{movieId}/shows")
    List<Map<String, Object>> getShows(@PathVariable("movieId") Long movieId);
}
