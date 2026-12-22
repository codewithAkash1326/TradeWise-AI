package com.tradewise.portfolioservice.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class HoldingResponse {

    private String symbol;
    private Integer quantity;
    private BigDecimal averageBuyPrice;
    private BigDecimal currentPrice;
    private BigDecimal currentValue;
    private BigDecimal invested;
    private BigDecimal pnl;
    private BigDecimal pnlPercent;
    private boolean isProfit;
}
