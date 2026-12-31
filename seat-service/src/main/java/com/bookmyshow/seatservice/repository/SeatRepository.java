package com.bookmyshow.seatservice.repository;

import com.bookmyshow.seatservice.entity.Seat;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface SeatRepository extends JpaRepository<Seat, Long> {

    List<Seat> findByShowIdOrderByIdAsc(Long showId);
    List<Seat> findByShowIdAndSeatNumberIn(Long showId, Collection<String> seatNumbers);
    long countByShowId(Long showId);
}
