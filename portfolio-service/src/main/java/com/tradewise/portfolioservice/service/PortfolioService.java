package com.tradewise.portfolioservice.service;

import com.tradewise.portfolioservice.dto.PortfolioResponse;
import com.tradewise.portfolioservice.entity.Holding;
import com.tradewise.portfolioservice.repository.HoldingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class PortfolioService {

    private final HoldingRepository holdingRepository;

    /*
      Get portfolio with current P&L calculation
     */
    public PortfolioResponse getPortfolio(String userId){

        List<Holding> holdings = holdingRepository.findByUserId(userId);

    }


}
