package com.bookmyshow.booking_service.service;

import com.bookmyshow.booking_service.client.MovieClient;
import com.bookmyshow.booking_service.client.PaymentClient;
import com.bookmyshow.booking_service.client.SeatClient;
import com.bookmyshow.booking_service.dto.*;
import com.bookmyshow.booking_service.entity.Booking;
import com.bookmyshow.booking_service.entity.BookingStatus;
import com.bookmyshow.booking_service.event.BookingEvent;
import com.bookmyshow.booking_service.event.BookingEventPublisher;
import com.bookmyshow.booking_service.exception.ApiException;
import com.bookmyshow.booking_service.repository.BookingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import feign.FeignException;

@Service
@Slf4j
@RequiredArgsConstructor
public class BookingService {

    private final BookingRepository bookingRepository;
    private final MovieClient movieClient;
    private final SeatClient seatClient;
    private final PaymentClient paymentClient;
    private final BookingEventPublisher eventPublisher;

    @Value("${booking.pending-timeout-minutes}")
    private long pendingTimeoutMinutes;

    public BookingResponse createBooking(Long userId, String email, CreateBookingRequest request){

        // Step 1: Get Show Details from Movie Service
        ShowDto show = movieClient.getShow(request.getShowId());

        // Step 2: Hold seats
        String holdId = UUID.randomUUID().toString();
        SeatRequest seatRequest = new SeatRequest(request.getShowId(), request.getSeatNumbers(), userId, holdId);
        try {
            seatClient.hold(seatRequest);
        } catch (FeignException.Conflict ex) {
            throw new ApiException(HttpStatus.CONFLICT, "A seat is no longer available. Choose another seat.");
        }

        // Step 3: PENDING Booking
        BigDecimal amount = show.getPrice().multiply(BigDecimal.valueOf(request.getSeatNumbers().size()));

        Booking booking = new Booking();
        booking.setUserId(userId);
        booking.setHoldId(holdId);
        booking.setUserEmail(email);
        booking.setShowId(show.getShowId());
        booking.setMovieTitle(show.getMovieTitle());
        booking.setTheatreName(show.getTheatreName());
        booking.setShowTime(show.getShowTime());
        booking.setSeats(String.join(",",request.getSeatNumbers()));
        booking.setAmount(amount);
        booking.setStatus(BookingStatus.PENDING);

        Booking savedBooking = bookingRepository.save(booking);


        // Step 4: Payment order
        PaymentDtos.OrderResponse orderResponse;

        try{
            orderResponse = paymentClient.createOrder(new PaymentDtos.CreateOrderRequest(savedBooking.getId(), amount));
        }
        catch (Exception e){
            log.warn("Could not create payment order for booking - failing booking and releasing seats", e);
            fail(savedBooking, "Payment order could not be created");
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Payment service unavailable - please try booking again");
        }

        savedBooking.setPaymentOrderId(orderResponse.getOrderId());
        savedBooking.setPaymentGatewayKeyId(orderResponse.getKeyId());
        bookingRepository.save(savedBooking);

        BookingResponse response = mapToBookingResponse(savedBooking);
        response.setPaymentMode(orderResponse.getMode());
        response.setPaymentGatewayKeyId(orderResponse.getKeyId());

        return response;
    }

    public BookingResponse confirmBooking(Long userId, Long bookingId, ConfirmBookingRequest request){

        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));

        if(!booking.getUserId().equals(userId)){
            throw new ApiException(HttpStatus.FORBIDDEN, "Not your booking");
        }

        if(booking.getStatus() != BookingStatus.PENDING){
            return mapToBookingResponse(booking);
        }

        // Step 5: verify payment
        PaymentDtos.VerifyResponse verifyResponse = paymentClient.verify(
                new PaymentDtos.VerifyRequest(bookingId, request.getPaymentId(), request.getSignature()));

        if(!verifyResponse.isValid()){
            log.warn("Payment verification failed for booking {} - seats still held for retry", bookingId);
            throw new ApiException(HttpStatus.BAD_REQUEST, "Payment verification failed - please retry");
        }

        booking.setPaymentId(request.getPaymentId());

        // Step 6: make the seats permanent
        try{
            seatClient.confirm(new SeatRequest(booking.getShowId(), seatList(booking), userId, booking.getHoldId()));
        }
        catch (Exception e){
            log.warn("Seat confirm failed for booking {} -> refunding", bookingId);
            paymentClient.refund(new PaymentDtos.RefundRequest(bookingId));
            fail(booking, "Seat hold expired - payment refunded");
            return mapToBookingResponse(booking);
        }

        // Step 7: DONE
        booking.setStatus(BookingStatus.CONFIRMED);
        bookingRepository.save(booking);
        eventPublisher.publish("booking.confirmed", mapToEvent(booking));
        return mapToBookingResponse(booking);
    }

    public BookingResponse cancelBooking(Long userId, Long bookingId){
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));

        if(!booking.getUserId().equals(userId)){
            throw new ApiException(HttpStatus.FORBIDDEN, "Not your booking");
        }

        if(booking.getStatus() == BookingStatus.PENDING){
            fail(booking, "Cancelled by user");
        }

        return mapToBookingResponse(booking);
    }

    // Clean up bookings the usr never paid for
    @Scheduled(fixedRate = 60000)
    public void expirePendingBookings(){
        LocalDateTime cutOff = LocalDateTime.now().minusMinutes(pendingTimeoutMinutes);
        bookingRepository.findByStatusAndCreatedAtBefore(BookingStatus.PENDING, cutOff)
                .forEach(b -> fail(b, "Payment not completed in time"));
    }

    public List<BookingResponse> myBookings(Long userId){
        return bookingRepository.findByUserIdOrderByCreatedAtDesc(userId)
                .stream().map(this::mapToBookingResponse).toList();
    }

    public BookingResponse getBooking(Long userId, Long bookingId){
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));

        if(!booking.getUserId().equals(userId)){
            throw new ApiException(HttpStatus.FORBIDDEN, "Not your booking");
        }

        return mapToBookingResponse(booking);
    }

    private List<String> seatList(Booking booking){
        return Arrays.asList(booking.getSeats().split(","));
    }

    private void fail(Booking booking, String reason){
        booking.setStatus(BookingStatus.FAILED);
        booking.setFailureReason(reason);
        bookingRepository.save(booking);

        try{
            seatClient.release(new SeatRequest(booking.getShowId(), seatList(booking), booking.getUserId(), booking.getHoldId()));
        }
        catch (Exception e){
            log.warn("Could not release seats for booking {}", booking.getId(), e);
        }

        eventPublisher.publish("booking.failed", mapToEvent(booking));
        log.info("Booking {} failed - {}", booking.getId(), reason);
    }

    private BookingEvent mapToEvent(Booking booking){
        BookingEvent event = new BookingEvent();
        event.setBookingId(booking.getId());
        event.setUserId(booking.getUserId());
        event.setUserEmail(booking.getUserEmail());
        event.setMovieTitle(booking.getMovieTitle());
        event.setTheatreName(booking.getTheatreName());
        event.setShowTime(booking.getShowTime());
        event.setSeats(booking.getSeats());
        event.setAmount(booking.getAmount());
        event.setStatus(booking.getStatus().name());
        event.setReason(booking.getFailureReason());

        return event;
    }

    private BookingResponse mapToBookingResponse(Booking booking){
        BookingResponse response = new BookingResponse();
        response.setBookingId(booking.getId());
        response.setShowId(booking.getShowId());
        response.setMovieTitle(booking.getMovieTitle());
        response.setTheatreName(booking.getTheatreName());
        response.setShowTime(booking.getShowTime());
        response.setSeats(booking.getSeats());
        response.setAmount(booking.getAmount());
        response.setStatus(booking.getStatus().name());
        response.setFailureReason(booking.getFailureReason());
        response.setCreatedAt(booking.getCreatedAt() == null ? null : booking.getCreatedAt().toString());
        response.setPaymentOrderId(booking.getPaymentOrderId());
        response.setPaymentGatewayKeyId(booking.getPaymentGatewayKeyId());
        if (booking.getStatus() == BookingStatus.PENDING && booking.getCreatedAt() != null) {
            LocalDateTime deadline = booking.getCreatedAt().plusMinutes(pendingTimeoutMinutes);
            response.setPaymentRemainingMs(Math.max(0, Duration.between(LocalDateTime.now(), deadline).toMillis()));
        }

        return response;
    }
}
