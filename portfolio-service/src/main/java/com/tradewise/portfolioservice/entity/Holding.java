package com.tradewise.portfolioservice.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "holdings" ,
        uniqueConstraints = @UniqueConstraint(
             columnNames = {"user_id","symbol"}
        )
)
@Data
@AllArgsConstructor
@NoArgsConstructor
public class Holding {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(name = "user_id")
    private String userId;

    @Column(nullable = false)
    private String symbol;

    @Column(nullable = false)
    private String companyName;

    private int quantity;

    @Column(precision = 15 , scale = 2)
    private BigDecimal averageBuyPrice;

    @Column(precision = 15 , scale = 2)
    private BigDecimal totalInvested;

    @UpdateTimestamp
    private LocalDateTime updatedAt;
}
