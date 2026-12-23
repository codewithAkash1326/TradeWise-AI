package com.tradewise.orderservice.controller;

import com.tradewise.orderservice.dto.OrderRequest;
import com.tradewise.orderservice.entity.Order;
import com.tradewise.orderservice.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.Page;

@RestController
@RequestMapping("/api/v1/orders")
@Slf4j
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;


    @PostMapping
    public ResponseEntity<Order> placeOrder(
            @RequestHeader("X-User-Id") String userId,
            @Valid @RequestBody OrderRequest request)
    {

        request.setUserId(userId);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(orderService.placeOrder(request));
    }


    @GetMapping("/{orderId}")
    public ResponseEntity<Order> getOrder(
            @PathVariable String orderId,
            @RequestHeader("X-User-Id") String userId
    ){

        Order order = orderService.getOrder(orderId);

        if(!order.getUserId().equals(userId)){
            return ResponseEntity.status(403).build();
        }

        return ResponseEntity.ok(order);
    }


    @GetMapping
    public ResponseEntity<Page<Order>> getMyOrder(
            @RequestHeader("X-User-Id") String userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ){

        return ResponseEntity.ok(
                orderService.getMyOrder(userId,page,size)
        );
    }


}
