package com.tradewise.marketdataservice.service;

import com.tradewise.marketdataservice.dto.StockPrice;
import com.tradewise.marketdataservice.entity.Stock;
import com.tradewise.marketdataservice.repository.StockRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
@RequiredArgsConstructor
@Order(2)
public class MarketDataService implements CommandLineRunner {

    private final StockRepository stockRepository;
    private final RedisTemplate<String,Object> redisTemplate;
    private final KafkaTemplate<String,Object> kafkaTemplate;
    private final Random random = new Random();


    private static final String PRICE_KEY_PREFIX = "stock:price:";
    private static final String PRICE_UPDATED_TOPIC = "stock.price.updated";

    private final SimpMessagingTemplate messagingTemplate;



    private final Map<String, StockPrice> stockPrices = new ConcurrentHashMap<>();


    @Override
    public void run(String ...args){
       log.info("Loading stock data");

        List<Stock> stocks = stockRepository.findByActiveTrue();

        if(stocks.isEmpty()){
            log.warn("No active stocks found");
            return;
        }

        stocks.forEach((stock)->{
            StockPrice stockPrice = new StockPrice();

            stockPrice.setChange(BigDecimal.ZERO);
            stockPrice.setChangePercent(BigDecimal.ZERO);
            stockPrice.setCompanyName(stock.getCompanyName());
            stockPrice.setHigh(stock.getInitialPrice());
            stockPrice.setLow(stock.getInitialPrice());
            stockPrice.setOpen(stock.getInitialPrice());
            stockPrice.setPrice(stock.getInitialPrice());
            stockPrice.setSymbol(stock.getSymbol());
            stockPrice.setTimestamp(LocalDateTime.now());
            stockPrice.setVolume(0L);

            stockPrices.put(stock.getSymbol(), stockPrice);

            log.info("Loaded stock : {} at {}",stock.getSymbol() , stock.getInitialPrice());


        });

        log.info("Initialized Stocks : {}" , stockPrices.size());

    }


    @Scheduled(fixedDelayString = "${market.price-update-interval}")
    public void UpdatePrice(){
        if(stockPrices.isEmpty()){
            log.warn("No stocks loaded");
            return;
        }

        stockPrices.forEach((symbol , currentStock)->{
                    BigDecimal oldPrice = currentStock.getPrice();

                    double priceMovement = (random.nextDouble() - 0.5) * 0.5;

                    BigDecimal priceChange = oldPrice.multiply(BigDecimal.valueOf(
                            priceMovement / 100
                    )).setScale(2, RoundingMode.HALF_UP);


                    BigDecimal newPrice = oldPrice.add(priceChange).setScale(2,RoundingMode.HALF_UP);

                    // PREVENT NEGATIVE PRICE
                    if(newPrice.compareTo(BigDecimal.valueOf(1)) < 0){
                        newPrice = BigDecimal.valueOf(1);
                    }

                    BigDecimal changeAmount = newPrice.subtract(currentStock.getOpen())
                            .setScale(1,RoundingMode.HALF_UP);

                    BigDecimal changePercent = changeAmount
                            .divide(currentStock.getOpen(),4,RoundingMode.HALF_UP)
                            .multiply(BigDecimal.valueOf(100))
                            .setScale(2,RoundingMode.HALF_UP);

                    // update high / low

                    BigDecimal newHigh = newPrice
                            .compareTo(currentStock.getHigh()) > 0
                            ? newPrice : currentStock.getHigh();

                    BigDecimal newLow = newPrice.compareTo(currentStock.getLow()) < 0
                            ? newPrice : currentStock.getLow();


                    currentStock.setPrice(newPrice);
                    currentStock.setLow(newLow);
                    currentStock.setHigh(newHigh);
                    currentStock.setChange(changeAmount);
                    currentStock.setChangePercent(changePercent);
                    currentStock.setTimestamp(LocalDateTime.now());


                    // 1 . Cache in redis
                    redisTemplate.opsForValue().set(
                            PRICE_KEY_PREFIX + symbol , currentStock
                    );

                    // 2. Broadcast via WebSocket to all clients
                    messagingTemplate.convertAndSend(
                            "/topic/prices"+symbol, currentStock
                    );

                    // 3. Publish to Kafka
                    Map<String,Object> priceUpdatedEvent = new HashMap<>();
                    priceUpdatedEvent.put("symbol",currentStock.getSymbol());
                    priceUpdatedEvent.put("price",newPrice);
                    priceUpdatedEvent.put("timestamp",LocalDateTime.now().toString());

                    kafkaTemplate.send(PRICE_UPDATED_TOPIC,symbol,priceUpdatedEvent);


        });

        log.debug("price updated for {} stocks",stockPrices.size());

    }

    public StockPrice getPrice(String symbol){

        Object cached = redisTemplate.opsForValue().get(PRICE_KEY_PREFIX+symbol);

        if(cached != null){
            return (StockPrice) cached;
        }

        // Fallback

        StockPrice price = stockPrices.get(symbol.toUpperCase());

        if(price == null){
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Stock not Found");
        }
        return price;
    }

    public List<StockPrice> getAllPrices(){
        return stockPrices.values().stream().toList();
    }

    public List<Stock> getAllStocks(){
        return stockRepository.findByActiveTrue();
    }
}
