package com.bookmyshow.paymentservice.controller;

import com.bookmyshow.paymentservice.dto.PaymentDtos;
import com.bookmyshow.paymentservice.service.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;


    @PostMapping("/createorder")
    public PaymentDtos.OrderResponse createOrder(@RequestBody PaymentDtos.CreateOrderRequest request){
        return paymentService.createOrder(request);
    }

    @PostMapping("/verify")
    public PaymentDtos.VerifyResponse verifyRequest(@RequestBody PaymentDtos.VerifyRequest request){
        return paymentService.verify(request);
    }

    @PostMapping("/refund")
    public ResponseEntity<Void> refund(@RequestBody PaymentDtos.RefundRequest request){
        paymentService.refund(request);
        return ResponseEntity.ok().build();
    }

}
