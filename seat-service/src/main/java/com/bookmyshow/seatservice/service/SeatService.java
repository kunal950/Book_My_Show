package com.bookmyshow.seatservice.service;

import com.bookmyshow.seatservice.dto.SeatRequest;
import com.bookmyshow.seatservice.dto.SeatResponse;
import com.bookmyshow.seatservice.entity.Seat;
import com.bookmyshow.seatservice.entity.SeatStatus;
import com.bookmyshow.seatservice.event.SeatChangedEvent;
import com.bookmyshow.seatservice.exception.ApiException;
import com.bookmyshow.seatservice.repository.SeatRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@Slf4j
@RequiredArgsConstructor
public class SeatService {

    private final SeatRepository seatRepository;
    private final SeatLockService seatLockService;
    private final ApplicationEventPublisher eventPublisher;

    public List<SeatResponse> getSeats(Long showId, Long userId) {
        List<Seat> seats = seatRepository.findByShowIdOrderByIdAsc(showId);

        if (seats.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "No seats for show: " + showId);
        }

        List<String> keys = seats.stream().map(s -> seatLockService.key(showId, s.getSeatNumber())).toList();
        List<Long> holdTimes = seatLockService.holdTimes(keys, userId);

        List<SeatResponse> result = new ArrayList<>();

        for(int i=0; i<seats.size() ; i++){
            Seat seat = seats.get(i);
            long remaining = holdTimes.get(i);
            SeatStatus status = seat.getStatus() == SeatStatus.BOOKED ? SeatStatus.BOOKED
                    : (remaining == 0 ? SeatStatus.AVAILABLE : SeatStatus.HELD);
            boolean mine = status == SeatStatus.HELD && remaining > 0;
            result.add(new SeatResponse(seat.getSeatNumber(), status, mine, mine ? remaining : 0));
        }

        return result;

    }

    public void select(Long showId, String number, Long userId) {
        List<Seat> seats = seatRepository.findByShowIdOrderByIdAsc(showId);
        List<String> keys = seats.stream().map(s -> seatLockService.key(showId, s.getSeatNumber())).toList();
        int index = keys.indexOf(seatLockService.key(showId, number));
        if (index < 0) throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid seat number");
        if (seats.get(index).getStatus() == SeatStatus.BOOKED) {
            throw new ApiException(HttpStatus.CONFLICT, "Seat " + number + " is already booked");
        }

        long result = seatLockService.select(keys, index, userId);
        if (result < 0) throw new ApiException(HttpStatus.BAD_REQUEST, "Select at most 10 seats");
        if (result == 0) throw new ApiException(HttpStatus.CONFLICT, "Seat " + number + " is already held");
        eventPublisher.publishEvent(new SeatChangedEvent(showId, number, "HELD"));
    }

    public void deselect(Long showId, String number, Long userId) {
        if (seatLockService.release(showId, number, seatLockService.selectionOwner(userId))) {
            eventPublisher.publishEvent(new SeatChangedEvent(showId, number, "AVAILABLE"));
        }
    }

    private String bookingOwner(SeatRequest request) {
        // Pending bookings created before this change used the numeric user ID.
        return request.getHoldId() == null ? request.getUserId().toString()
                : "booking:" + request.getUserId() + ":" + request.getHoldId();
    }

    public void holdSeats(SeatRequest request){
        validateSeatNumbers(request);
        List<Seat> seats = seatRepository.findByShowIdAndSeatNumberIn(request.getShowId(), request.getSeatNumbers());

        if(seats.size() != request.getSeatNumbers().size()){
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid Seat number(s)");
        }

        seats.stream().filter(s -> s.getStatus() == SeatStatus.BOOKED).findFirst().ifPresent(
                s -> {
                    throw new ApiException(HttpStatus.CONFLICT, "Seat "+s.getSeatNumber()+" is already booked");
                });

        long conflict = seatLockService.checkout(request.getShowId(), request.getSeatNumbers(),
                request.getUserId(), bookingOwner(request));
        if (conflict != 0) {
            String number = request.getSeatNumbers().get((int) conflict - 1);
            throw new ApiException(HttpStatus.CONFLICT, "Seat " + number + " is already held");
        }
        request.getSeatNumbers().forEach(number ->
                eventPublisher.publishEvent(new SeatChangedEvent(request.getShowId(), number, "HELD")));
    }

    @Transactional
    public void confirmSeats(SeatRequest request){
        validateSeatNumbers(request);

        for (String seatNumber : request.getSeatNumbers()){
            if(!seatLockService.isOwner(request.getShowId(), seatNumber, bookingOwner(request))){
                throw new ApiException(HttpStatus.CONFLICT, "Hold expired for seat "+seatNumber);
            }
        }

        List<Seat> seats = seatRepository.findByShowIdAndSeatNumberIn(request.getShowId(), request.getSeatNumbers());

        if(seats.size() != request.getSeatNumbers().size()){
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid Seat number(s)");
        }

        for (Seat seat : seats){
            if(seat.getStatus() == SeatStatus.BOOKED){
                throw  new ApiException(HttpStatus.CONFLICT, "Seat "+seat.getSeatNumber()+" is already booked");
            }
            seat.setStatus(SeatStatus.BOOKED);
            seat.setBookedBy(request.getUserId());
        }

        seatRepository.saveAllAndFlush(seats);

        // Publish inside the transaction
        request.getSeatNumbers().forEach(
                s -> eventPublisher.publishEvent(new SeatChangedEvent(request.getShowId(), s, "BOOKED")));


        // Release the temporary REDIS LOCK
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                request.getSeatNumbers().forEach(seatNumber -> {
                    try{
                        seatLockService.release(request.getShowId(), seatNumber, bookingOwner(request));
                    }
                    catch (Exception e){
                        log.error("Could not release Redis lock after booking commit");
                    }
                });
            }
        });
        log.info("Seats {} booked for show {} by user {}", request.getSeatNumbers(), request.getShowId(), request.getUserId());
    }

    public void releaseSeats(SeatRequest request){
        validateSeatNumbers(request);

        List<Seat> seats = seatRepository.findByShowIdAndSeatNumberIn(request.getShowId(), request.getSeatNumbers());

        if(seats.size() != request.getSeatNumbers().size()){
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid Seat number(s)");
        }

        for(Seat seat : seats){
            if(seat.getStatus() == SeatStatus.BOOKED){
                log.warn("Ignoring release request for already booked seats");
                continue;
            }

            boolean released = seatLockService.release(request.getShowId(), seat.getSeatNumber(), bookingOwner(request));
            if(released){
                eventPublisher.publishEvent(new SeatChangedEvent(
                        request.getShowId(), seat.getSeatNumber(), "AVAILABLE"
                ));
            }
        }
        log.info("Processed release request for seats {} in show {}", request.getSeatNumbers(), request.getShowId());
    }


    private void validateSeatNumbers(SeatRequest request){
        Set<String> uniqueSeatNumbers = new HashSet<>(request.getSeatNumbers());
        if (uniqueSeatNumbers.stream().anyMatch(n -> n == null || !n.matches("[A-Z][1-9][0-9]*"))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid seat number");
        }
        if(uniqueSeatNumbers.size() != request.getSeatNumbers().size()){
            throw new ApiException(HttpStatus.BAD_REQUEST, "Duplicate seat numbers are not allowed");
        }
    }

}
