package com.example.auction.lot.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CreateLotRequest(
        String title,
        String description,
        Long categoryId,
        BigDecimal startPrice,
        BigDecimal minBidStep,
        LocalDateTime startAt,
        LocalDateTime endAt
) {}
