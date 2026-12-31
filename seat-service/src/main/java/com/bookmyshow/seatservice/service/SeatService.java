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

    public List<SeatResponse> getSeats(Long showId) {
        List<Seat> seats = seatRepository.findByShowIdOrderByIdAsc(showId);

        if (seats.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "No seats for show: " + showId);
        }

        List<String> keys = seats.stream().map(s -> seatLockService.key(showId, s.getSeatNumber())).toList();
        List<String> owners = seatLockService.owners(keys);


        List<SeatResponse> result = new ArrayList<>();

        for(int i=0; i<seats.size() ; i++){
            Seat seat = seats.get(i);
            SeatStatus status = seat.getStatus() == SeatStatus.BOOKED ? SeatStatus.BOOKED
                    : (owners != null && owners.get(i) != null ? SeatStatus.HELD : SeatStatus.AVAILABLE);

            result.add(new SeatResponse(seat.getSeatNumber(), status));
        }

        return result;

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

        List<String> locked = new ArrayList<>();

        for(String seatNumber : request.getSeatNumbers()){
            if(seatLockService.tryLock(request.getShowId(), seatNumber, request.getUserId())){
                locked.add(seatNumber);
            }
            else {
                locked.forEach(s ->seatLockService.release(request.getShowId(), s, request.getUserId()));
                throw new ApiException(HttpStatus.CONFLICT, "Seat "+seatNumber+" is being booked by someone else");
            }
        }

        log.info("User {} holds seats {} for show {}", request.getUserId(), locked, request.getShowId());
        locked.forEach(s -> eventPublisher.publishEvent(new SeatChangedEvent(request.getShowId(), s, "HELD")));

    }

    @Transactional
    public void confirmSeats(SeatRequest request){
        validateSeatNumbers(request);

        for (String seatNumber : request.getSeatNumbers()){
            if(!seatLockService.isOwner(request.getShowId(), seatNumber, request.getUserId())){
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
                        seatLockService.release(request.getUserId(), seatNumber, request.getUserId());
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

            boolean released = seatLockService.release(request.getShowId(), seat.getSeatNumber(), request.getUserId());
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
        if(uniqueSeatNumbers.size() != request.getSeatNumbers().size()){
            throw new ApiException(HttpStatus.BAD_REQUEST, "Duplicate seat numbers are not allowed");
        }
    }






















}
