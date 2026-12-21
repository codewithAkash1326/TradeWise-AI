package com.tradewise.portfolioservice.client;

import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(name = "market-data-service" , url = "${market.service.url}")
public interface MarketDataClient {
}
