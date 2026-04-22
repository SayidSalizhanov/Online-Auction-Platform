package com.example.auction.auction;

import com.example.auction.bid.BidRepository;
import com.example.auction.kafka.KafkaProducerService;
import com.example.auction.kafka.event.AuctionCompletedEvent;
import com.example.auction.kafka.event.AuctionEndingSoonEvent;
import com.example.auction.kafka.event.LotPublishedEvent;
import com.example.auction.lot.LotRepository;
import com.example.auction.lot.domain.Lot;
import com.example.auction.lot.domain.LotStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;

@Slf4j
@Component
@RequiredArgsConstructor
public class AuctionScheduler {

    private final LotRepository lotRepository;
    private final BidRepository bidRepository;
    private final KafkaProducerService kafkaProducer;
    private final StringRedisTemplate redisTemplate;

    @Scheduled(fixedDelay = 30_000)
    @Transactional
    public void closeExpiredAuctions() {
        var expired = lotRepository.findByStatusAndEndAtBefore(LotStatus.ACTIVE, LocalDateTime.now());
        for (Lot lot : expired) {
            int totalBids = bidRepository.countByLotId(lot.getId());
            if (totalBids == 0) {
                lot.setStatus(LotStatus.CANCELLED);
            } else {
                lot.setStatus(LotStatus.COMPLETED);
                lot.setWinnerPrice(lot.getCurrentPrice());
            }
            lotRepository.save(lot);
            kafkaProducer.send("auction.completed", new AuctionCompletedEvent(
                    lot.getId(), lot.getWinnerId(), lot.getCurrentPrice(), totalBids));
            log.info("Closed auction for lot {}, status={}", lot.getId(), lot.getStatus());
        }
    }

    @Scheduled(fixedDelay = 60_000)
    public void notifyEndingSoon() {
        LocalDateTime now = LocalDateTime.now();
        var soonEnding = lotRepository.findByStatusAndEndAtBetween(LotStatus.ACTIVE, now, now.plusMinutes(5));
        for (Lot lot : soonEnding) {
            String notifiedKey = "lot:ending_notified:" + lot.getId();
            Boolean set = redisTemplate.opsForValue().setIfAbsent(notifiedKey, "1", Duration.ofMinutes(10));
            if (Boolean.TRUE.equals(set)) {
                kafkaProducer.send("auction.ending.soon", new AuctionEndingSoonEvent(lot.getId(), lot.getEndAt()));
                log.info("Notified ending soon for lot {}", lot.getId());
            }
        }
    }

    @Scheduled(fixedDelay = 3_600_000)
    @Transactional
    public void activateScheduledLots() {
        var toActivate = lotRepository.findByStatusAndStartAtBefore(LotStatus.DRAFT, LocalDateTime.now());
        for (Lot lot : toActivate) {
            if (lot.getStartAt() != null) {
                lot.setStatus(LotStatus.ACTIVE);
                lotRepository.save(lot);
                kafkaProducer.send("lot.published", new LotPublishedEvent(lot.getId(), lot.getSellerId(), lot.getTitle()));
                log.info("Activated scheduled lot {}", lot.getId());
            }
        }
    }
}
