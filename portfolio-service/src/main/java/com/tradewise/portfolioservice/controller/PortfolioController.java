package com.tradewise.portfolioservice.controller;

import com.tradewise.portfolioservice.dto.PortfolioResponse;
import com.tradewise.portfolioservice.service.PortfolioService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/portfolio")
@RequiredArgsConstructor
public class PortfolioController {

    private final PortfolioService portfolioService;

     /*
        Get my portfolio with live P & L
     */
    @GetMapping("/me")
    public ResponseEntity<PortfolioResponse> getMyPortfolio(
            @RequestHeader("X-User-Id") String userId){

        return ResponseEntity.ok(portfolioService.getPortfolio(userId));

    }


     /*
        fetch the portfolio of a user - only used for internal calls
     */
    @GetMapping("/internal/{userId}")
    public ResponseEntity<PortfolioResponse> getPortfolio(
            @PathVariable String userId){

        return ResponseEntity.ok(portfolioService.getPortfolio(userId));

    }

    @PostMapping("/internal/{userId}/sell")
    public ResponseEntity<Void> sellHolding(
            @PathVariable String userId,
            @RequestParam String symbol,
            @RequestParam int quantity) {
        portfolioService.sellHolding(userId, symbol, quantity);
        return ResponseEntity.noContent().build();
    }


}
