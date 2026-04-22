package com.example.auction.kafka.event;

import java.time.LocalDateTime;

public record AuctionEndingSoonEvent(Long lotId, LocalDateTime endAt) {}
