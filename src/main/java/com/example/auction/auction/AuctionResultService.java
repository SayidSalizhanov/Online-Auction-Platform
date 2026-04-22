package com.example.auction.auction;

import com.example.auction.auction.domain.AuctionResult;
import com.example.auction.bid.BidRepository;
import com.example.auction.bid.domain.Bid;
import com.example.auction.kafka.event.AuctionCompletedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuctionResultService {

    private final AuctionResultRepository auctionResultRepository;
    private final BidRepository bidRepository;

    @KafkaListener(topics = "auction.completed", groupId = "auction-result-group")
    @Transactional
    public void handleAuctionCompleted(AuctionCompletedEvent event) {
        if (auctionResultRepository.existsByLotId(event.lotId())) {
            log.info("Result already recorded for lot {}", event.lotId());
            return;
        }

        List<Bid> bids = bidRepository.findByLotIdOrderByAmountDesc(event.lotId());
        if (!bids.isEmpty()) {
            Bid winningBid = bids.get(0);
            winningBid.setWinning(true);
            bidRepository.save(winningBid);
        }

        AuctionResult result = AuctionResult.builder()
                .lotId(event.lotId())
                .winnerId(event.winnerId())
                .finalPrice(event.finalPrice())
                .totalBids(event.totalBids())
                .createdAt(LocalDateTime.now())
                .build();
        auctionResultRepository.save(result);
        log.info("Recorded result for lot {}: winner={}, price={}", event.lotId(), event.winnerId(), event.finalPrice());
    }
}
