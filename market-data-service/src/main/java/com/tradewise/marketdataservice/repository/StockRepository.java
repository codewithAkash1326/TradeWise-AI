package com.tradewise.marketdataservice.repository;

import com.tradewise.marketdataservice.entity.Stock;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StockRepository extends JpaRepository<Stock,String> {

    List<Stock> findByActiveTrue();
}
