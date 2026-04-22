package com.example.auction.audit;

import com.example.auction.kafka.event.BidPlacedEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class AuditConsumer {

    @KafkaListener(topics = "bid.placed", groupId = "audit-group")
    public void onBidPlaced(BidPlacedEvent event) {
        log.info("[AUDIT] Bid placed: lot={}, bidder={}, amount={}, at={}",
                event.lotId(), event.bidderId(), event.amount(), event.placedAt());
    }
}
