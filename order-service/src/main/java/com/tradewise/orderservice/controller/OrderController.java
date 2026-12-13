package com.tradewise.orderservice.controller;

import com.tradewise.orderservice.dto.OrderRequest;
import com.tradewise.orderservice.entity.Order;
import com.tradewise.orderservice.service.OrderService;
import jakarta.validation.Valid;
import jakarta.websocket.server.PathParam;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.w3c.dom.stylesheets.LinkStyle;

import java.util.List;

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


    @GetMapping
    public ResponseEntity<Order> getOrder(
            @PathVariable String orderId,
            @RequestHeader("X-User-Id") String userId
    ){

        Order order = OrderService.getOrder(orderId);

        if(!order.getUserId().equals(userId)){
            return ResponseEntity.status(403).build();
        }

        return ResponseEntity.ok(order);
    }


    @GetMapping
    public ResponseEntity<List<Order>> getMyOrder(
            @RequestHeader("X-User-Id") String userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ){

        return ResponseEntity.ok(
                OrderService.getMyOrders(userId,page,size)
        );
    }


}
