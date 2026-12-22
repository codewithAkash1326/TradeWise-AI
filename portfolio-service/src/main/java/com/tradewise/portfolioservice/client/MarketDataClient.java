package com.tradewise.portfolioservice.client;

import com.tradewise.portfolioservice.dto.StockPrice;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "market-data-service" , url = "${market.service.url}")
public interface MarketDataClient {

    @GetMapping("/api/v1/market/stocks/{symbol}")
    StockPrice getStockPrice(@PathVariable String symbol);
}
