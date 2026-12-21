package com.tradewise.orderservice.service;

import com.tradewise.orderservice.clients.MarketDataClient;
import com.tradewise.orderservice.clients.UserServiceClient;
import com.tradewise.orderservice.dto.OrderRequest;
import com.tradewise.orderservice.dto.StockPrice;
import com.tradewise.orderservice.entity.Order;
import com.tradewise.orderservice.entity.OrderStatus;
import com.tradewise.orderservice.entity.OrderType;
import com.tradewise.orderservice.repository.OrderRepository;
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
import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final MarketDataClient marketDataClient;
    private final UserServiceClient userServiceClient;
    private final KafkaTemplate<String,Object> kafkaTemplate;


    private static final String ORDER_EXECUTED_TOPIC = "order.executed";
    private static final String ORDER_FAILED_TOPIC = "order.failed";


   /*
       1 - Get Current Price from the market
       2 - Calculate total amount
       3 - Execute
       4 - Publish Order event to kafka
    */

    public Order placeOrder(OrderRequest request){
         log.info("Placing {} order: {} x {} for user: {}" ,
                 request.getType() , request.getQuantity() ,
                 request.getSymbol() , request.getUserId());

        validateOrder(request);


        StockPrice priceData = marketDataClient.getStockPrice(request.getSymbol().toUpperCase());

        BigDecimal currentPrice = priceData.getPrice();

        BigDecimal totalAmount = currentPrice.multiply(BigDecimal.valueOf(request.getQuantity()));

        Order order = new Order();
        order.setUserId(request.getUserId());
        order.setStatus(OrderStatus.PENDING);
        order.setSymbol(request.getSymbol());
        order.setType(request.getType());
        order.setTotalAmount(totalAmount);
        order.setPrice(currentPrice);
        order.setQuantity(request.getQuantity());


        Order savedOrder = orderRepository.save(order);
        log.info("Order created : {}",savedOrder.getId());



        try{

            if(request.getType().equals(OrderType.BUY_ORDER)){
                userServiceClient.deductFunds(request.getUserId(),totalAmount);
            }
            else{
                userServiceClient.creditFunds(request.getUserId(),totalAmount);
            }

            savedOrder.setStatus(OrderStatus.EXECUTED);
            savedOrder.setExecutedAt(LocalDateTime.now());
            orderRepository.save(savedOrder);

            log.info("Order Executed: {} {} x {} at {}" ,
                    request.getType(),request.getQuantity(),
                    request.getSymbol() , currentPrice
            );

            publishOrderEvent(ORDER_EXECUTED_TOPIC,savedOrder,null);


        } catch (Exception e) {
            savedOrder.setStatus(OrderStatus.FAILED);
            savedOrder.setFailureReason(e.getMessage());
            orderRepository.save(savedOrder);

            log.error("Order Failed : {} , reason: {}",savedOrder.getId() , e.getMessage());

            publishOrderEvent(ORDER_FAILED_TOPIC,savedOrder,e.getMessage());
        }

        return savedOrder;

    }

    private void publishOrderEvent(String topic , Order order ,String reason){

        Map<String,Object> orderEvent = new HashMap<>();
        orderEvent.put("orderId",order.getId());
        orderEvent.put("userId",order.getUserId());
        orderEvent.put("symbol",order.getSymbol());
        orderEvent.put("type",order.getType().name());
        orderEvent.put("quantity",order.getQuantity());
        orderEvent.put("price",order.getPrice());
        orderEvent.put("totalAmount",order.getTotalAmount());
        orderEvent.put("status",order.getStatus());
        if(reason != null) orderEvent.put("reason",reason);

        kafkaTemplate.send(topic,order.getId(),orderEvent);

        log.info("Event published: {} for : {}",topic , order.getId());

    }

    private void validateOrder(OrderRequest request) {

        if (request.getQuantity() <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Quantity must be greater than zero"
            );
        }

        if (request.getSymbol() == null ||
                request.getSymbol().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Stock symbol is required"
            );
        }

        if (request.getType() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Order type is required"
            );
        }
    }




    /**
     * Get the Order with OrderId
     */
    public Order getOrder(String orderId){

        return orderRepository.findById(orderId)
                .orElseThrow(()-> new ResponseStatusException( HttpStatus.NOT_FOUND, "Order not found"));
    }





    /**
     * Fetch the orders in Pages
     */

    public Page<Order> getMyOrder(String userId , int page , int size){

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by("createdAt").descending()
        );

        return orderRepository.findByUserId(userId,pageable);

    }

    
}
