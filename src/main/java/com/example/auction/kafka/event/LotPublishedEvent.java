package com.example.auction.kafka.event;

public record LotPublishedEvent(Long lotId, Long sellerId, String title) {}
