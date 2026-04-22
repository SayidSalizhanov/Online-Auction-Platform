package com.example.auction.kafka.event;

import java.math.BigDecimal;

public record AuctionCompletedEvent(Long lotId, Long winnerId, BigDecimal finalPrice, int totalBids) {}
