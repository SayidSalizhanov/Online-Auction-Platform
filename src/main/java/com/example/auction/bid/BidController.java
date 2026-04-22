package com.example.auction.bid;

import com.example.auction.bid.dto.BidResponse;
import com.example.auction.user.domain.User;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/bids")
@RequiredArgsConstructor
public class BidController {

    private final BidService bidService;

    @GetMapping("/my")
    public ResponseEntity<Page<BidResponse>> myBids(@AuthenticationPrincipal User user,
                                                     @RequestParam(defaultValue = "0") int page,
                                                     @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(bidService.getMyBids(user, page, size));
    }
}
