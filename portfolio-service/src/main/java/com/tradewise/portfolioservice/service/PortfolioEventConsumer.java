package com.tradewise.portfolioservice.service;

import com.tradewise.portfolioservice.entity.Holding;
import com.tradewise.portfolioservice.repository.HoldingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.Locale;

@Service
@Slf4j
@RequiredArgsConstructor
public class PortfolioEventConsumer {

    private final HoldingRepository holdingRepository;

    @KafkaListener(topics = "order.executed")
    @Transactional
    public void consumeOrderExecuted(@Payload Map<String,Object> payload){
            String userId = (String) payload.get("userId");
            String symbol = ((String) payload.get("symbol")).trim().toUpperCase(Locale.ROOT);
            String type = (String) payload.get("type");

            int quantity = Integer.parseInt(payload.get("quantity").toString());

            BigDecimal price = new  BigDecimal(
                    payload.get("price").toString()
            );

            log.info("Updating portfolio - user : {} {} x {} at {}" ,
                    userId , symbol , quantity , price);


            if("BUY_ORDER".equals(type)){
                addHolding(userId,symbol,price,quantity);
            }
            // SELL holdings are deducted synchronously by sellHolding().

    }



    private void addHolding(String userId , String symbol , BigDecimal price , int quantity){

            Holding holding = holdingRepository
                             .findHoldingForUpdate(userId, symbol)
                             .orElse(null);

            if(holding == null){

                // First time user buying this stock

                holding = new Holding();
                holding.setSymbol(symbol);
                holding.setCompanyName(symbol);
                holding.setQuantity(quantity);
                holding.setUserId(userId);
                holding.setAverageBuyPrice(price);
                holding.setTotalInvested(
                        price.multiply(BigDecimal.valueOf(quantity))

                );

            }
            else{

                // User already have this stock in portfolio , we have to just update it

                int new_quantity = quantity + holding.getQuantity();
                BigDecimal newInvested = holding.getTotalInvested()
                                         .add(price.multiply(BigDecimal.valueOf(quantity)));
                BigDecimal newAveragePrice = newInvested
                                           .divide(BigDecimal.valueOf(new_quantity) , 2 , RoundingMode.HALF_UP);


                holding.setTotalInvested(newInvested);
                holding.setQuantity(new_quantity);
                holding.setAverageBuyPrice(newAveragePrice);


            }

            holdingRepository.save(holding);
            log.info("Holding updated : {} {} shares of {}" , userId , holding.getQuantity() , symbol);
    }



}
