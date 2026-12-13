package com.tradewise.orderservice.service;

import com.tradewise.orderservice.dto.OrderRequest;
import com.tradewise.orderservice.entity.Order;
import com.tradewise.orderservice.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;



//    public Order placeOrder(OrderRequest request){
//         log.info("Placing {} order: {} x {} for user: {}" ,
//                 request.getType() , request.getQuantity() ,
//                 request.getSymbol() , request.getUserId());
//
//
//        Map<String,Object> priceData =
//    }


    /**
     * Get the Order with OrderId
     * @param orderId
     * @return
     */
    public Order getOrder(String orderId){

        return orderRepository.findById(orderId)
                .orElseThrow(()-> new ResponseStatusException( HttpStatus.NOT_FOUND, "Order not found"));
    }


    /**
     * Fetch the orders in Pages
     * @param userId
     * @param page
     * @param size
     * @return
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
