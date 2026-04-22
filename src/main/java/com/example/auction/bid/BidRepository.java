package com.example.auction.bid;

import com.example.auction.bid.domain.Bid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BidRepository extends JpaRepository<Bid, Long> {
    Page<Bid> findByLotId(Long lotId, Pageable pageable);
    Page<Bid> findByBidderId(Long bidderId, Pageable pageable);
    int countByLotId(Long lotId);
    Optional<Bid> findByLotIdAndIsWinningTrue(Long lotId);
    List<Bid> findByLotIdOrderByAmountDesc(Long lotId);
}
