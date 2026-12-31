package com.bookmyshow.paymentservice.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

public class PaymentDtos {

    @Data
    @NoArgsConstructor
    public static class CreateOrderRequest{
        private Long bookingId;
        private BigDecimal amount;
    }

    @Data @NoArgsConstructor @AllArgsConstructor
    public static class OrderResponse{
        private String orderId;
        private String mode;
        private String keyId;
    }

    @Data @NoArgsConstructor
    public static class VerifyRequest{
        private Long bookingId;
        private String paymentId;
        private String signature;
    }

    @Data @NoArgsConstructor @AllArgsConstructor
    public static class VerifyResponse{
        private boolean valid;
    }

    @Data @NoArgsConstructor @AllArgsConstructor
    public static class RefundRequest{
        private Long bookingId;
    }

}
