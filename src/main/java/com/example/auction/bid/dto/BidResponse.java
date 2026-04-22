package com.example.auction.bid.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record BidResponse(Long id, Long lotId, Long bidderId, BigDecimal amount, LocalDateTime placedAt, boolean isWinning) {}
