package com.bookmyshow.seatservice.config;

import com.bookmyshow.seatservice.entity.Seat;
import com.bookmyshow.seatservice.entity.SeatStatus;
import com.bookmyshow.seatservice.repository.SeatRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private static final int SHOWS = 6;
    private static final String ROWS = "ABCDEFGH";
    private static final int SEATS_PER_ROW = 10;

    private final SeatRepository seatRepository;

    @Override
    public void run(String... args) throws Exception {

        for (long showId = 1; showId <= SHOWS; showId++){
            if(seatRepository.countByShowId(showId) > 0) continue;
            List<Seat> seats = new ArrayList<>();

            for(char row : ROWS.toCharArray()){
                for(int n = 1; n <= SEATS_PER_ROW; n++){
                    seats.add(Seat.builder().showId(showId).seatNumber(""+row+n)
                            .status(SeatStatus.AVAILABLE).build());
                }
            }
            seatRepository.saveAll(seats);
            log.info("Seeded {} seats for show {}", seats.size(), showId);
        }
    }
}
