package com.example.auction.bid;

import com.example.auction.auction.AuctionResultRepository;
import com.example.auction.auction.domain.AuctionResult;
import com.example.auction.bid.domain.Bid;
import com.example.auction.bid.dto.BidResponse;
import com.example.auction.bid.dto.PlaceBidRequest;
import com.example.auction.exception.AuctionException;
import com.example.auction.kafka.KafkaProducerService;
import com.example.auction.kafka.event.BidPlacedEvent;
import com.example.auction.lot.LotRepository;
import com.example.auction.lot.domain.Lot;
import com.example.auction.lot.domain.LotStatus;
import com.example.auction.ratelimit.RateLimit;
import com.example.auction.user.domain.User;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class BidService {

    private final BidRepository bidRepository;
    private final LotRepository lotRepository;
    private final AuctionResultRepository auctionResultRepository;
    private final KafkaProducerService kafkaProducer;
    private final StringRedisTemplate redisTemplate;

    @RateLimit(maxRequests = 30, windowSeconds = 60)
    @Transactional
    public BidResponse placeBid(Long lotId, PlaceBidRequest request, User bidder) {
        String lockKey = "lot:bid_lock:" + lotId;
        Boolean locked = redisTemplate.opsForValue().setIfAbsent(lockKey, "1", Duration.ofSeconds(5));
        if (!Boolean.TRUE.equals(locked)) {
            throw new AuctionException("Lot is busy, try again in a moment", HttpStatus.CONFLICT);
        }
        try {
            Lot lot = lotRepository.findById(lotId)
                    .orElseThrow(() -> new AuctionException("Lot not found", HttpStatus.NOT_FOUND));

            if (lot.getStatus() != LotStatus.ACTIVE) {
                throw new AuctionException("Lot is not active", HttpStatus.BAD_REQUEST);
            }
            if (!LocalDateTime.now().isBefore(lot.getEndAt())) {
                throw new AuctionException("Auction has ended", HttpStatus.BAD_REQUEST);
            }

            BigDecimal minRequired = lot.getCurrentPrice().add(lot.getMinBidStep());
            if (request.amount().compareTo(minRequired) < 0) {
                throw new AuctionException(
                        "Bid must be at least " + minRequired, HttpStatus.BAD_REQUEST);
            }

            // Anti-sniping: продлить если ставка в последние 2 минуты
            if (LocalDateTime.now().isAfter(lot.getEndAt().minusMinutes(2))) {
                lot.setEndAt(lot.getEndAt().plusMinutes(2));
            }

            lot.setCurrentPrice(request.amount());
            lot.setWinnerId(bidder.getId());
            lotRepository.save(lot);

            Bid bid = Bid.builder()
                    .lotId(lotId)
                    .bidderId(bidder.getId())
                    .amount(request.amount())
                    .placedAt(LocalDateTime.now())
                    .isWinning(false)
                    .build();
            bidRepository.save(bid);

            // Обновляем Redis
            redisTemplate.opsForHash().putAll("lot:current_bid:" + lotId, Map.of(
                    "amount", request.amount().toString(),
                    "bidderId", bidder.getId().toString(),
                    "updatedAt", LocalDateTime.now().toString()
            ));

            kafkaProducer.send("bid.placed", new BidPlacedEvent(lotId, bidder.getId(), request.amount(), bid.getPlacedAt()));
            return toResponse(bid);
        } finally {
            redisTemplate.delete(lockKey);
        }
    }

    public Page<BidResponse> getLotBids(Long lotId, int page, int size) {
        return bidRepository.findByLotId(lotId, PageRequest.of(page, size, Sort.by("placedAt").descending()))
                .map(this::toResponse);
    }

    public Page<BidResponse> getMyBids(User user, int page, int size) {
        return bidRepository.findByBidderId(user.getId(), PageRequest.of(page, size, Sort.by("placedAt").descending()))
                .map(this::toResponse);
    }

    public AuctionResult getLotResult(Long lotId) {
        return auctionResultRepository.findByLotId(lotId)
                .orElseThrow(() -> new AuctionException("Result not found for lot " + lotId, HttpStatus.NOT_FOUND));
    }

    private BidResponse toResponse(Bid bid) {
        return new BidResponse(bid.getId(), bid.getLotId(), bid.getBidderId(),
                bid.getAmount(), bid.getPlacedAt(), bid.isWinning());
    }
}
