package com.example.auction.kafka.event;

public record AuctionCancelledEvent(Long lotId, String reason) {}
