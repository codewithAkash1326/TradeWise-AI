package com.tradewise.portfolioservice.service;

import com.tradewise.portfolioservice.client.MarketDataClient;
import com.tradewise.portfolioservice.dto.HoldingResponse;
import com.tradewise.portfolioservice.dto.PortfolioResponse;
import com.tradewise.portfolioservice.dto.StockPrice;
import com.tradewise.portfolioservice.entity.Holding;
import com.tradewise.portfolioservice.repository.HoldingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.Locale;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class PortfolioService {

    private final HoldingRepository holdingRepository;
    private final MarketDataClient marketDataClient;

    @Transactional
    public void sellHolding(String userId, String symbol, int quantity) {
        if (userId == null || userId.isBlank() || symbol == null || symbol.isBlank() || quantity <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid sell request");
        }

        Holding holding = holdingRepository.findHoldingForUpdate(userId, symbol.trim().toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Holding not found"));
        if (holding.getQuantity() < quantity) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Insufficient shares");
        }

        int remaining = holding.getQuantity() - quantity;
        
        if (remaining == 0) {
            holdingRepository.delete(holding);
        } else {
            BigDecimal remainingInvested = holding.getTotalInvested()
                    .multiply(BigDecimal.valueOf(remaining))
                    .divide(BigDecimal.valueOf(holding.getQuantity()), 2, RoundingMode.HALF_UP);
            holding.setQuantity(remaining);
            holding.setTotalInvested(remainingInvested);
        }
    }

    /*
      Get portfolio with current P&L calculation
     */
    public PortfolioResponse getPortfolio(String userId){

        List<Holding> holdings = holdingRepository.findByUserId(userId);

        List<HoldingResponse> portfolioItems = new ArrayList<>();

        BigDecimal totalInvested = BigDecimal.ZERO;
        BigDecimal currentValue = BigDecimal.ZERO;


        for(Holding holding : holdings){

            try {

                StockPrice priceData = marketDataClient.getStockPrice(holding.getSymbol());

                BigDecimal currentPrice = priceData.getPrice();

                BigDecimal holdingsValue = currentPrice.multiply(BigDecimal.valueOf(holding.getQuantity()));

                BigDecimal invested = holding.getTotalInvested();

                BigDecimal pnl = holdingsValue.subtract(invested);

                BigDecimal pnlPercent = pnl.divide(invested,4, RoundingMode.HALF_UP)
                                        .multiply(BigDecimal.valueOf(100))
                                        .setScale(2,RoundingMode.HALF_UP);


                HoldingResponse item = new HoldingResponse();

                item.setSymbol(holding.getSymbol());
                item.setQuantity(holding.getQuantity());
                item.setAverageBuyPrice(holding.getAverageBuyPrice());
                item.setCurrentPrice(currentPrice);
                item.setCurrentValue(holdingsValue);
                item.setInvested(holding.getTotalInvested());
                item.setPnl(pnl);
                item.setPnlPercent(pnlPercent);
                item.setProfit(pnl.compareTo(BigDecimal.ZERO) > 0);

                portfolioItems.add(item);


                totalInvested = totalInvested.add(invested);
                currentValue = currentValue.add(holdingsValue);


            } catch (Exception e) {

                log.error("Error Fetching price for {} : {}" , holding.getSymbol() , e.getMessage());
            }

        }

        BigDecimal totalPnl = currentValue.subtract(totalInvested);
        BigDecimal totalPnlPercent = totalInvested
                .compareTo(BigDecimal.ZERO) > 0
                ?  totalPnl.divide(totalInvested , 4 , RoundingMode.HALF_UP )
                .multiply(BigDecimal.valueOf(100)).setScale(2,RoundingMode.HALF_UP)
                : BigDecimal.ZERO;


        PortfolioResponse response = new PortfolioResponse();

        response.setUserId(userId);
        response.setTotalInvested(totalInvested);
        response.setCurrentValue(currentValue);
        response.setTotalPnl(totalPnl);
        response.setTotalPnlPercent(totalPnlPercent);
        response.setProfit(totalPnl.compareTo(BigDecimal.ZERO) > 0);
        response.setHoldings(portfolioItems);

        return response;


    }


}
