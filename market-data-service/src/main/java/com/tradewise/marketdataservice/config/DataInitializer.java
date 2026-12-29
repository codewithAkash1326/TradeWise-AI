package com.tradewise.marketdataservice.config;

import com.tradewise.marketdataservice.entity.Stock;
import com.tradewise.marketdataservice.repository.StockRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
@RequiredArgsConstructor
@Order(1)
public class DataInitializer implements CommandLineRunner {

    private final StockRepository stockRepository;


    @Override
    public void run(String... args) throws Exception {

        List<Stock> stocks = List.of(
                new Stock("RELIANCE", "Reliance Industries", new BigDecimal("1250.00"), "NSE", "INR", true),
                new Stock("TCS", "Tata Consultancy Services", new BigDecimal("3500.00"), "NSE", "INR", true),
                new Stock("HDFCBANK", "HDFC Bank", new BigDecimal("1700.00"), "NSE", "INR", true),
                new Stock("ICICIBANK", "ICICI Bank", new BigDecimal("1250.00"), "NSE", "INR", true),
                new Stock("INFY", "Infosys", new BigDecimal("1800.00"), "NSE", "INR", true),
                new Stock("SBIN", "State Bank of India", new BigDecimal("750.00"), "NSE", "INR", true),
                new Stock("BHARTIARTL", "Bharti Airtel", new BigDecimal("1600.00"), "NSE", "INR", true),
                new Stock("ITC", "ITC Limited", new BigDecimal("450.00"), "NSE", "INR", true),
                new Stock("TATAMOTORS", "Tata Motors", new BigDecimal("700.00"), "NSE", "INR", true),
                new Stock("TATASTEEL", "Tata Steel", new BigDecimal("160.00"), "NSE", "INR", true),
                new Stock("WIPRO", "Wipro Limited", new BigDecimal("300.00"), "NSE", "INR", true),
                new Stock("HCLTECH", "HCL Technologies", new BigDecimal("1650.00"), "NSE", "INR", true),
                new Stock("BAJFINANCE", "Bajaj Finance", new BigDecimal("7500.00"), "NSE", "INR", true),
                new Stock("KOTAKBANK", "Kotak Mahindra Bank", new BigDecimal("1800.00"), "NSE", "INR", true),
                new Stock("LT", "Larsen & Toubro", new BigDecimal("3600.00"), "NSE", "INR", true),
                new Stock("MARUTI", "Maruti Suzuki India", new BigDecimal("12000.00"), "NSE", "INR", true),
                new Stock("SUNPHARMA", "Sun Pharmaceutical", new BigDecimal("1700.00"), "NSE", "INR", true),
                new Stock("TITAN", "Titan Company", new BigDecimal("3500.00"), "NSE", "INR", true),
                new Stock("NTPC", "NTPC Limited", new BigDecimal("350.00"), "NSE", "INR", true),
                new Stock("POWERGRID", "Power Grid Corporation", new BigDecimal("300.00"), "NSE", "INR", true)
        );

        stockRepository.saveAll(stocks);

    }


}
