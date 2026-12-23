package com.tradewise.orderservice.clients;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "portfolio-service", url = "${portfolio.service.url}")
public interface PortfolioClient {
    @PostMapping("/api/v1/portfolio/internal/{userId}/sell")
    void sellHolding(@PathVariable("userId") String userId,
                     @RequestParam("symbol") String symbol,
                     @RequestParam("quantity") int quantity);
}
