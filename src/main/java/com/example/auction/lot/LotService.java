package com.example.auction.lot;

import com.example.auction.exception.AuctionException;
import com.example.auction.kafka.KafkaProducerService;
import com.example.auction.kafka.event.AuctionCancelledEvent;
import com.example.auction.kafka.event.LotPublishedEvent;
import com.example.auction.lot.domain.Lot;
import com.example.auction.lot.domain.LotStatus;
import com.example.auction.lot.dto.CreateLotRequest;
import com.example.auction.lot.dto.LotFilterRequest;
import com.example.auction.lot.dto.LotResponse;
import com.example.auction.user.domain.User;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LotService {

    private final LotRepository lotRepository;
    private final KafkaProducerService kafkaProducer;
    private final StringRedisTemplate redisTemplate;

    @Transactional
    public LotResponse createLot(CreateLotRequest request, User seller) {
        var lot = Lot.builder()
                .sellerId(seller.getId())
                .title(request.title())
                .description(request.description())
                .categoryId(request.categoryId())
                .status(LotStatus.DRAFT)
                .startPrice(request.startPrice())
                .currentPrice(request.startPrice())
                .minBidStep(request.minBidStep() != null ? request.minBidStep() : BigDecimal.ONE)
                .startAt(request.startAt())
                .endAt(request.endAt())
                .createdAt(LocalDateTime.now())
                .build();
        return toResponse(lotRepository.save(lot));
    }

    @Transactional
    public LotResponse updateLot(Long id, CreateLotRequest request, User seller) {
        Lot lot = getLotOrThrow(id);
        assertOwner(lot, seller);
        if (lot.getStatus() != LotStatus.DRAFT) {
            throw new AuctionException("Only DRAFT lots can be edited", HttpStatus.BAD_REQUEST);
        }
        lot.setTitle(request.title());
        lot.setDescription(request.description());
        lot.setCategoryId(request.categoryId());
        lot.setStartPrice(request.startPrice());
        lot.setCurrentPrice(request.startPrice());
        lot.setMinBidStep(request.minBidStep() != null ? request.minBidStep() : BigDecimal.ONE);
        lot.setStartAt(request.startAt());
        lot.setEndAt(request.endAt());
        return toResponse(lotRepository.save(lot));
    }

    @Transactional
    public LotResponse publishLot(Long id, User seller) {
        Lot lot = getLotOrThrow(id);
        assertOwner(lot, seller);
        if (lot.getStatus() != LotStatus.DRAFT) {
            throw new AuctionException("Only DRAFT lots can be published", HttpStatus.BAD_REQUEST);
        }
        boolean activateNow = lot.getStartAt() == null || !lot.getStartAt().isAfter(LocalDateTime.now());
        lot.setStatus(activateNow ? LotStatus.ACTIVE : LotStatus.DRAFT);
        lotRepository.save(lot);
        if (activateNow) {
            kafkaProducer.send("lot.published", new LotPublishedEvent(lot.getId(), lot.getSellerId(), lot.getTitle()));
        }
        return toResponse(lot);
    }

    @Transactional
    public void cancelLot(Long id, User seller) {
        Lot lot = getLotOrThrow(id);
        assertOwner(lot, seller);
        if (lot.getStatus() == LotStatus.COMPLETED) {
            throw new AuctionException("Cannot cancel completed auction", HttpStatus.BAD_REQUEST);
        }
        lot.setStatus(LotStatus.CANCELLED);
        lotRepository.save(lot);
        kafkaProducer.send("auction.cancelled", new AuctionCancelledEvent(lot.getId(), "Cancelled by seller"));
    }

    public Page<LotResponse> getActiveLots(LotFilterRequest filter, int page, int size) {
        Sort sort = buildSort(filter.sortBy());
        Pageable pageable = PageRequest.of(page, size, sort);
        Specification<Lot> spec = buildSpec(filter);
        return lotRepository.findAll(spec, pageable).map(this::toResponse);
    }

    public LotResponse getLot(Long id) {
        Lot lot = getLotOrThrow(id);
        LotResponse response = toResponse(lot);
        // Обогащаем текущей ценой из Redis если есть
        String redisPrice = (String) redisTemplate.opsForHash().get("lot:current_bid:" + id, "amount");
        if (redisPrice != null) {
            return new LotResponse(response.id(), response.sellerId(), response.title(), response.description(),
                    response.categoryId(), response.status(), response.startPrice(),
                    new BigDecimal(redisPrice), response.minBidStep(), response.startAt(), response.endAt(),
                    response.winnerId(), response.winnerPrice(), response.createdAt());
        }
        return response;
    }

    public List<LotResponse> getMyLots(User seller, LotStatus status) {
        List<Lot> lots = status != null
                ? lotRepository.findBySellerIdAndStatus(seller.getId(), status)
                : lotRepository.findBySellerId(seller.getId());
        return lots.stream().map(this::toResponse).toList();
    }

    @Transactional
    public void watchLot(Long id, User user) {
        getLotOrThrow(id);
        redisTemplate.opsForSet().add("lot:watchers:" + id, user.getId().toString());
    }

    public Lot getLotOrThrow(Long id) {
        return lotRepository.findById(id)
                .orElseThrow(() -> new AuctionException("Lot not found", HttpStatus.NOT_FOUND));
    }

    public LotResponse toResponse(Lot lot) {
        return new LotResponse(lot.getId(), lot.getSellerId(), lot.getTitle(), lot.getDescription(),
                lot.getCategoryId(), lot.getStatus(), lot.getStartPrice(), lot.getCurrentPrice(),
                lot.getMinBidStep(), lot.getStartAt(), lot.getEndAt(), lot.getWinnerId(),
                lot.getWinnerPrice(), lot.getCreatedAt());
    }

    private void assertOwner(Lot lot, User user) {
        if (!lot.getSellerId().equals(user.getId())) {
            throw new AuctionException("Not the owner of this lot", HttpStatus.FORBIDDEN);
        }
    }

    private Sort buildSort(String sortBy) {
        if ("price_asc".equals(sortBy)) return Sort.by("currentPrice").ascending();
        if ("price_desc".equals(sortBy)) return Sort.by("currentPrice").descending();
        if ("end_asc".equals(sortBy)) return Sort.by("endAt").ascending();
        return Sort.by("createdAt").descending();
    }

    private Specification<Lot> buildSpec(LotFilterRequest filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("status"), LotStatus.ACTIVE));
            if (filter.categoryId() != null) {
                predicates.add(cb.equal(root.get("categoryId"), filter.categoryId()));
            }
            if (filter.minPrice() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("currentPrice"), filter.minPrice()));
            }
            if (filter.maxPrice() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("currentPrice"), filter.maxPrice()));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
