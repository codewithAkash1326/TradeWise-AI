package com.tradewise.orderservice.clients;

import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(url = "")
public interface UserServiceClient {
}
