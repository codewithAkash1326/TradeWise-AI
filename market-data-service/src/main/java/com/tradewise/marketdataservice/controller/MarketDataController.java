package com.tradewise.marketdataservice.controller;

import com.tradewise.marketdataservice.dto.StockPrice;
import com.tradewise.marketdataservice.entity.Stock;
import com.tradewise.marketdataservice.service.MarketDataService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/market")
@Slf4j
@RequiredArgsConstructor
public class MarketDataController {

    private final MarketDataService marketDataService;

    /**
     * Get all stocks with current prices
     */
    @GetMapping("/stocks")
    public ResponseEntity<List<StockPrice>> getAllStocks(){
        return ResponseEntity.ok(marketDataService.getAllPrices());
    }


    @GetMapping("/stocks/{symbol}")
    public ResponseEntity<StockPrice> getStockPrice(@PathVariable String symbol){

        return ResponseEntity.ok(
                marketDataService.getPrice(symbol.toUpperCase())
        );
    }


    /**
     * Get all stocks
     * Shows which stocks are available for trading
     */
    @GetMapping("/stocks/list")
    public ResponseEntity<List<Stock>> getStockList(){
        return ResponseEntity.ok(marketDataService.getAllStocks());
    }




}
