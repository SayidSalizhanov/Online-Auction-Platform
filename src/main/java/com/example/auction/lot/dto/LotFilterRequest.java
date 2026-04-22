package com.example.auction.lot.dto;

import java.math.BigDecimal;

public record LotFilterRequest(
        Long categoryId,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        String sortBy
) {}
