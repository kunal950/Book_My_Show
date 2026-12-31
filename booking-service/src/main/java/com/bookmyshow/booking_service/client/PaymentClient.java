package com.bookmyshow.booking_service.client;

import com.bookmyshow.booking_service.dto.CreateBookingRequest;
import com.bookmyshow.booking_service.dto.PaymentDtos;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "payment-service", url = "${payment.service.url}")
public interface PaymentClient {

    @PostMapping("/api/v1/payments/createorder")
    PaymentDtos.OrderResponse createOrder(@RequestBody PaymentDtos.CreateOrderRequest request);

    @PostMapping("/api/v1/payments/verify")
    PaymentDtos.VerifyResponse verify(@RequestBody PaymentDtos.VerifyRequest request);

    @PostMapping("/api/v1/payments/refund")
    void refund(@RequestBody PaymentDtos.RefundRequest request);

}
