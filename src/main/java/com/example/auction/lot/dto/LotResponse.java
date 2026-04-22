package com.example.auction.lot.dto;

import com.example.auction.lot.domain.LotStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record LotResponse(
        Long id,
        Long sellerId,
        String title,
        String description,
        Long categoryId,
        LotStatus status,
        BigDecimal startPrice,
        BigDecimal currentPrice,
        BigDecimal minBidStep,
        LocalDateTime startAt,
        LocalDateTime endAt,
        Long winnerId,
        BigDecimal winnerPrice,
        LocalDateTime createdAt
) {}
