package com.example.auction.kafka.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record BidPlacedEvent(Long lotId, Long bidderId, BigDecimal amount, LocalDateTime placedAt) {}
