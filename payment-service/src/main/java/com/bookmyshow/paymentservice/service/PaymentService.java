package com.bookmyshow.paymentservice.service;

import com.bookmyshow.paymentservice.dto.PaymentDtos;
import com.bookmyshow.paymentservice.entity.Payment;
import com.bookmyshow.paymentservice.entity.PaymentStatus;
import com.bookmyshow.paymentservice.exception.ApiException;
import com.bookmyshow.paymentservice.repository.PaymentRepository;
import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import com.razorpay.Utils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import jakarta.annotation.PostConstruct;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
@Slf4j
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final Environment environment;

    @Value("${payment.mode:RAZORPAY}")
    private String mode;

    @PostConstruct
    void checkMode() {
        if ("MOCK".equals(mode) && environment.matchesProfiles("local")) {
            log.warn("Local mock checkout is enabled. No money will be charged.");
        } else if (!"RAZORPAY".equals(mode)) {
            throw new IllegalStateException("Use RAZORPAY or enable MOCK only with the local profile");
        }
    }

    @Value("${payment.key-id}")
    private String keyId;

    @Value("${payment.key-secret}")
    private String keySecret;

    public PaymentDtos.OrderResponse createOrder(PaymentDtos.CreateOrderRequest request){

        var existing  = paymentRepository.findByBookingId(request.getBookingId());
        if(existing.isPresent()){
            return orderResponse(existing.get().getOrderId());
        }

        String orderId = "MOCK".equals(mode)
                ? "order_mock_" + request.getBookingId()
                : createRazorpayOrder(request);
        Payment payment = new Payment();
        payment.setBookingId(request.getBookingId());
        payment.setAmount(request.getAmount());
        payment.setOrderId(orderId);
        payment.setStatus(PaymentStatus.CREATED);
        paymentRepository.save(payment);
        return orderResponse(orderId);
    }

    private PaymentDtos.OrderResponse orderResponse(String orderId) {
        boolean mock = orderId.startsWith("order_mock_");
        return new PaymentDtos.OrderResponse(orderId, mock ? "MOCK" : "RAZORPAY", mock ? null : keyId);
    }

    private String createRazorpayOrder(PaymentDtos.CreateOrderRequest request) {
        try {
            RazorpayClient client = new RazorpayClient(keyId, keySecret);
            JSONObject options = new JSONObject();
            options.put("amount", request.getAmount().multiply(BigDecimal.valueOf(100)).intValue());
            options.put("currency", "INR");
            options.put("receipt", "booking_"+request.getBookingId());
            Order order = client.orders.create(options);
            return order.get("id");
        }
        catch (Exception e){
            log.error("Razorpay order failed: {}", e.getMessage());
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Could not create payment order");
        }

    }

    public PaymentDtos.VerifyResponse verify(PaymentDtos.VerifyRequest request){
        Payment payment = paymentRepository.findByBookingId(request.getBookingId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Payment not found"));

        boolean mockOrder = payment.getOrderId().startsWith("order_mock_");
        if (mockOrder != "MOCK".equals(mode)) {
            return new PaymentDtos.VerifyResponse(false);
        }
        if(payment.getStatus() == PaymentStatus.SUCCESS){
            return new PaymentDtos.VerifyResponse(true);
        }

        boolean valid;
        if (mockOrder) {
            valid = "mock".equals(request.getSignature()) && request.getPaymentId() != null
                    && request.getPaymentId().startsWith("pay_mock_");
        } else {
            try {
                JSONObject jsonObject = new JSONObject();
                jsonObject.put("razorpay_order_id", payment.getOrderId());
                jsonObject.put("razorpay_payment_id", request.getPaymentId());
                jsonObject.put("razorpay_signature", request.getSignature());
                valid = Utils.verifyPaymentSignature(jsonObject, keySecret);
            } catch (Exception e) {
                valid = false;
            }
        }

        payment.setPaymentId(request.getPaymentId());
        payment.setStatus(valid ? PaymentStatus.SUCCESS : PaymentStatus.FAILED);
        paymentRepository.save(payment);
        log.info("Payment for booking {} verified: {}", request.getBookingId(), valid);

        return new PaymentDtos.VerifyResponse(valid);
    }

    public void refund(PaymentDtos.RefundRequest request) {
        Payment payment = paymentRepository.findByBookingId(request.getBookingId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Payment not found"));

        if (payment.getStatus() == PaymentStatus.REFUNDED) return;

        if (payment.getPaymentId() != null && !payment.getOrderId().startsWith("order_mock_")){

            try {
                RazorpayClient client = new RazorpayClient(keyId, keySecret);
                JSONObject options = new JSONObject();
                options.put("amount", payment.getAmount().multiply(BigDecimal.valueOf(100)).intValue());
                client.payments.refund(payment.getPaymentId(), options);
            } catch (Exception e) {
                log.error("Razorpay Refund failed for booking {}: {}", request.getBookingId(), e.getMessage());
                throw new ApiException(HttpStatus.BAD_GATEWAY, "Refund Failed");
            }
        }

        payment.setStatus(PaymentStatus.REFUNDED);
        paymentRepository.save(payment);
        log.info("Payment for booking {} REFUNDED", request.getBookingId());
    }

}
