package com.tradewise.orderservice.service;

import com.tradewise.orderservice.clients.MarketDataClient;
import com.tradewise.orderservice.clients.PortfolioClient;
import com.tradewise.orderservice.clients.UserServiceClient;
import com.tradewise.orderservice.dto.OrderRequest;
import com.tradewise.orderservice.dto.StockPrice;
import com.tradewise.orderservice.entity.Order;
import com.tradewise.orderservice.entity.OrderStatus;
import com.tradewise.orderservice.entity.OrderType;
import com.tradewise.orderservice.repository.OrderRepository;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final MarketDataClient marketDataClient;
    private final UserServiceClient userServiceClient;
    private final PortfolioClient portfolioClient;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    private static final String ORDER_EXECUTED_TOPIC = "order.executed";
    private static final String ORDER_FAILED_TOPIC = "order.failed";

    public Order placeOrder(OrderRequest request) {
        validateOrder(request);
        String symbol = request.getSymbol().trim().toUpperCase(Locale.ROOT);
        log.info("Placing {} order: {} x {} for user {}", request.getType(),
                request.getQuantity(), symbol, request.getUserId());

        StockPrice priceData;
        try {
            priceData = marketDataClient.getStockPrice(symbol);
        } catch (FeignException e) {
            if (e.status() == 404) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Stock not found", e);
            }
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Market data unavailable", e);
        }
        if (priceData == null || priceData.getPrice() == null || priceData.getPrice().signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Invalid market price");
        }

        BigDecimal currentPrice = priceData.getPrice();
        BigDecimal totalAmount = currentPrice.multiply(BigDecimal.valueOf(request.getQuantity()));

        Order order = new Order();
        order.setUserId(request.getUserId());
        order.setStatus(OrderStatus.PENDING);
        order.setSymbol(symbol);
        order.setType(request.getType());
        order.setTotalAmount(totalAmount);
        order.setPrice(currentPrice);
        order.setQuantity(request.getQuantity());
        Order savedOrder = orderRepository.save(order);

        boolean sharesDeducted = false;


        try {
            if (request.getType() == OrderType.BUY_ORDER) {

                userServiceClient.deductFunds(request.getUserId(), totalAmount);

            } else if (request.getType() == OrderType.SELL_ORDER) {

                portfolioClient.sellHolding(request.getUserId(), symbol, request.getQuantity());

                sharesDeducted = true;

                userServiceClient.creditFunds(request.getUserId(), totalAmount);
            }
        } catch (Exception e) {

            HttpStatus status = HttpStatus.SERVICE_UNAVAILABLE;

            String reason = "Trading service unavailable; check order before retrying";
            
            if (e instanceof FeignException feign &&
                    (feign.status() == 422 || feign.status() == 404 || feign.status() == 400)) {
                status = HttpStatus.UNPROCESSABLE_ENTITY;
                reason = "Order rejected by wallet or portfolio service";
            }
            if (sharesDeducted) {
                reason = "Shares deducted; wallet credit needs manual review";
                log.error("Manual review required for SELL order {}", savedOrder.getId());
            }
            savedOrder.setStatus(OrderStatus.FAILED);
            savedOrder.setFailureReason(reason);

            orderRepository.save(savedOrder);

            log.error("Order failed: {}, reason: {}", savedOrder.getId(), e.getMessage());

            publishOrderEvent(ORDER_FAILED_TOPIC, savedOrder, reason);

            throw new ResponseStatusException(status, reason, e);
        }

        savedOrder.setStatus(OrderStatus.EXECUTED);
        savedOrder.setExecutedAt(LocalDateTime.now());

        orderRepository.save(savedOrder);

        log.info("Order executed: {}", savedOrder.getId());

        publishOrderEvent(ORDER_EXECUTED_TOPIC, savedOrder, null);

        return savedOrder;
    }

    private void publishOrderEvent(String topic, Order order, String reason) {
        Map<String, Object> event = new HashMap<>();
        event.put("orderId", order.getId());
        event.put("userId", order.getUserId());
        event.put("symbol", order.getSymbol());
        event.put("type", order.getType().name());
        event.put("quantity", order.getQuantity());
        event.put("price", order.getPrice());
        event.put("totalAmount", order.getTotalAmount());
        event.put("status", order.getStatus());
        if (reason != null) event.put("reason", reason);
        try {
            kafkaTemplate.send(topic, order.getId(), event)
                    .whenComplete((result, error) -> {
                        if (error != null) log.error("Event publication failed for order {}", order.getId(), error);
                    });
        } catch (RuntimeException e) {
            log.error("Event publication failed for order {}", order.getId(), e);
        }
    }

    private void validateOrder(OrderRequest request) {
        if (request.getUserId() == null || request.getUserId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "User ID is required");
        }
        if (request.getQuantity() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quantity must be greater than zero");
        }
        if (request.getSymbol() == null || request.getSymbol().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Stock symbol is required");
        }
        if (request.getType() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Order type is required");
        }
    }

    public Order getOrder(String orderId) {
        return orderRepository.findById(orderId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
    }

    public Page<Order> getMyOrder(String userId, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        return orderRepository.findByUserId(userId, pageable);
    }
}
