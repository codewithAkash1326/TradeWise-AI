package com.tradewise.orderservice.dto;

import com.tradewise.orderservice.entity.OrderType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class OrderRequest {

    private String userId;

    @NotBlank(message = "Stock Symbol is required")
    private String symbol;

    @NotBlank(message = "Order Type is required")
    private OrderType type;

    @Min(value = 1,message = "Quantity should be not less than 1")
    private int quantity;


}
