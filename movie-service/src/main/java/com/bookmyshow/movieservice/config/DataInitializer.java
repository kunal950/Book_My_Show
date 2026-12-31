package com.bookmyshow.movieservice.config;

import com.bookmyshow.movieservice.entity.Movie;
import com.bookmyshow.movieservice.entity.Show;
import com.bookmyshow.movieservice.entity.Theatre;
import com.bookmyshow.movieservice.repository.MovieRepository;
import com.bookmyshow.movieservice.repository.ShowRepository;
import com.bookmyshow.movieservice.repository.TheatreRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final MovieRepository movieRepository;
    private final ShowRepository showRepository;
    private final TheatreRepository theatreRepository;

    @Override
    public void run(String... args) throws Exception {

        if(showRepository.count() > 0) return;

        Movie Avengers = movieRepository.save(
                         Movie.builder()
                        .title("Avengers - Doomsday")
                        .genre("Action")
                        .language("English")
                        .durationMinutes(152)
                        .description("Avengers - Doomsday")
                        .build());

        Movie Heist = movieRepository.save(
                Movie.builder()
                        .title("MoneyHeist")
                        .genre("Action")
                        .language("Spanish")
                        .durationMinutes(155)
                        .description("MoneyHeist of Spain")
                        .build());

        Movie Galaxy = movieRepository.save(
                Movie.builder()
                        .title("Galaxy Run")
                        .genre("Sci-Fi")
                        .language("English")
                        .durationMinutes(144)
                        .description("Galaxy Run")
                        .build());

        Theatre centralNewYorkPark = theatreRepository.save(
                Theatre.builder()
                        .name("Broadway Theatre")
                        .city("New York")
                        .locality("1681 Broadway")
                        .address("1681 Broadway, New York")
                        .build());


        Theatre AmsterdamTheatre = theatreRepository.save(
                Theatre.builder()
                        .name("New Amsterdam Theatre")
                        .city("New York")
                        .locality("New Amsterdam Theatre")
                        .address("New Amsterdam Theatre, New York")
                        .build());


        LocalDate tomorrow = LocalDate.now().plusDays(1);
        showRepository.save(
                Show.builder()
                        .movie(Avengers)
                        .theatre(centralNewYorkPark)
                        .showTime(tomorrow.atTime(LocalTime.of(18, 0)))
                        .price(BigDecimal.valueOf(40))
                        .build());
        showRepository.save(
                Show.builder()
                        .movie(Avengers)
                        .theatre(AmsterdamTheatre)
                        .showTime(tomorrow.atTime(LocalTime.of(21, 0)))
                        .price(BigDecimal.valueOf(50))
                        .build());
        showRepository.save(
                Show.builder()
                        .movie(Heist)
                        .theatre(centralNewYorkPark)
                        .showTime(tomorrow.atTime(LocalTime.of(15, 0)))
                        .price(BigDecimal.valueOf(40))
                        .build());
        showRepository.save(
                Show.builder()
                        .movie(Galaxy)
                        .theatre(AmsterdamTheatre)
                        .showTime(tomorrow.atTime(LocalTime.of(19, 30)))
                        .price(BigDecimal.valueOf(45))
                        .build());
        showRepository.save(
                Show.builder()
                        .movie(Avengers)
                        .theatre(centralNewYorkPark)
                        .showTime(tomorrow.atTime(LocalTime.of(21, 30)))
                        .price(BigDecimal.valueOf(55))
                        .build());
        showRepository.save(
                Show.builder()
                        .movie(Galaxy)
                        .theatre(AmsterdamTheatre)
                        .showTime(tomorrow.atTime(LocalTime.of(22, 0)))
                        .price(BigDecimal.valueOf(55))
                        .build());

        log.info("Seeded {} movies, {} theatres,  {} shows",
                movieRepository.count(), theatreRepository.count(), showRepository.count());

    }
}
