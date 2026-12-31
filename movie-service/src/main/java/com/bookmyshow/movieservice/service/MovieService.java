package com.bookmyshow.movieservice.service;

import com.bookmyshow.movieservice.dto.ShowResponse;
import com.bookmyshow.movieservice.entity.Movie;
import com.bookmyshow.movieservice.entity.Show;
import com.bookmyshow.movieservice.exception.ApiException;
import com.bookmyshow.movieservice.repository.MovieRepository;
import com.bookmyshow.movieservice.repository.ShowRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class MovieService {

    private final MovieRepository movieRepository;
    private final ShowRepository showRepository;

    @Cacheable("movies")
    public List<Movie> getAllMovies(){
        return movieRepository.findAll();
    }

    public Movie getMovie(Long id){
        return movieRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Movie not found: "+id));
    }


    @Cacheable(value = "movieShows", key = "#movieId")
    public List<ShowResponse> getShowsForMovie(Long movieId){
        return new ArrayList<>(showRepository.findByMovieIdOrderByShowTime(movieId)
                .stream().map(this::mapToShowResponse).toList());
    }

    public ShowResponse getShow(Long showId){
        return showRepository.findById(showId).map(this::mapToShowResponse)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Movie not found: "+showId));
    }

    public List<ShowResponse> searchShows(String city, String genre){
        String normalizeCity = normalizeFilter(city);
        String normalizeGenre = normalizeFilter(genre);

        return showRepository.searchShows(normalizeCity, normalizeGenre)
                .stream().map(this::mapToShowResponse).toList();
    }

    private String normalizeFilter(String value){
        return value == null || value.isBlank() ? null : value.trim();
    }

    private ShowResponse mapToShowResponse(Show s){
        ShowResponse response = new ShowResponse();
        response.setShowId(s.getId());
        response.setMovieId(s.getMovie().getId());
        response.setMovieTitle(s.getMovie().getTitle());
        response.setGenre(s.getMovie().getGenre());
        response.setTheatreName(s.getTheatre().getName());
        response.setCity(s.getTheatre().getCity());
        response.setTheatreLocality(s.getTheatre().getLocality());
        response.setTheatreAddress(s.getTheatre().getAddress());
        response.setShowTime(s.getShowTime().toString());
        response.setPrice(s.getPrice());

        return response;
    }



















}
