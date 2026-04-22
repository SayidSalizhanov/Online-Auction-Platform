package com.example.auction.auction;

import com.example.auction.auction.domain.AuctionResult;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AuctionResultRepository extends JpaRepository<AuctionResult, Long> {
    Optional<AuctionResult> findByLotId(Long lotId);
    boolean existsByLotId(Long lotId);
}
