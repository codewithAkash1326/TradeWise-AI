package com.tradewise.orderservice.clients;

import com.tradewise.orderservice.dto.UserResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;

@FeignClient(name = "user-service" , url = "${user.service.url}")
public interface UserServiceClient {

    @PostMapping("/api/v1/users/internal/{userId}/funds/deduct")
    UserResponse deductFunds(@PathVariable String userId, @RequestParam BigDecimal amount);


    @PostMapping("/api/v1/users/internal/{userId}/funds/credit")
    UserResponse creditFunds(@PathVariable String userId, @RequestParam BigDecimal amount);


}
