package com.example.auction.auction.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "auction_results")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuctionResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "lot_id", unique = true, nullable = false)
    private Long lotId;

    @Column(name = "winner_id")
    private Long winnerId;

    @Column(name = "final_price", precision = 19, scale = 2)
    private BigDecimal finalPrice;

    @Column(name = "total_bids")
    private Integer totalBids;

    @Column(name = "created_at")
    private LocalDateTime createdAt;
}
