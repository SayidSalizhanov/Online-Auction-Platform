package com.example.auction.lot;

import com.example.auction.lot.domain.Lot;
import com.example.auction.lot.domain.LotStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.LocalDateTime;
import java.util.List;

public interface LotRepository extends JpaRepository<Lot, Long>, JpaSpecificationExecutor<Lot> {
    List<Lot> findBySellerIdAndStatus(Long sellerId, LotStatus status);
    List<Lot> findBySellerId(Long sellerId);
    List<Lot> findByStatusAndEndAtBefore(LotStatus status, LocalDateTime time);
    List<Lot> findByStatusAndEndAtBetween(LotStatus status, LocalDateTime from, LocalDateTime to);
    List<Lot> findByStatusAndStartAtBefore(LotStatus status, LocalDateTime time);
}
