package com.tradewise.userservice.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@AllArgsConstructor
@Data
@NoArgsConstructor
public class AuthResponse {

    private String email;

    private String userId;

    private String firstName;

    private String lastName;

    private String accessToken;

    private String refreshToken;

    private String tokenType = "Bearer";

    private BigDecimal walletBalance;
}
