package com.tradewise.orderservice.clients;

import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(name = "user-service" , url = "${user-service-url}")
public interface UserServiceClient {


}
