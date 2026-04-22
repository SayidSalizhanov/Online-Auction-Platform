package com.example.auction.notification;

import com.example.auction.kafka.event.AuctionCancelledEvent;
import com.example.auction.kafka.event.AuctionEndingSoonEvent;
import com.example.auction.kafka.event.LotPublishedEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class NotificationConsumer {

    @KafkaListener(topics = "lot.published", groupId = "notification-group")
    public void onLotPublished(LotPublishedEvent event) {
        log.info("[NOTIFY] New lot published: '{}' (id={})", event.title(), event.lotId());
    }

    @KafkaListener(topics = "auction.ending.soon", groupId = "notification-group")
    public void onAuctionEndingSoon(AuctionEndingSoonEvent event) {
        log.info("[NOTIFY] Auction ending soon: lot={}, endAt={}", event.lotId(), event.endAt());
    }

    @KafkaListener(topics = "auction.cancelled", groupId = "notification-group")
    public void onAuctionCancelled(AuctionCancelledEvent event) {
        log.info("[NOTIFY] Auction cancelled: lot={}, reason={}", event.lotId(), event.reason());
    }
}
