package com.example.auction.lot;

import com.example.auction.bid.BidService;
import com.example.auction.bid.dto.BidResponse;
import com.example.auction.bid.dto.PlaceBidRequest;
import com.example.auction.lot.domain.LotStatus;
import com.example.auction.lot.dto.CreateLotRequest;
import com.example.auction.lot.dto.LotFilterRequest;
import com.example.auction.lot.dto.LotResponse;
import com.example.auction.user.domain.User;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/lots")
@RequiredArgsConstructor
public class LotController {

    private final LotService lotService;
    private final BidService bidService;

    @PostMapping
    public ResponseEntity<LotResponse> create(@RequestBody CreateLotRequest request,
                                               @AuthenticationPrincipal User user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(lotService.createLot(request, user));
    }

    @PutMapping("/{id}")
    public ResponseEntity<LotResponse> update(@PathVariable Long id,
                                               @RequestBody CreateLotRequest request,
                                               @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(lotService.updateLot(id, request, user));
    }

    @PostMapping("/{id}/publish")
    public ResponseEntity<LotResponse> publish(@PathVariable Long id,
                                                @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(lotService.publishLot(id, user));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> cancel(@PathVariable Long id, @AuthenticationPrincipal User user) {
        lotService.cancelLot(id, user);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/my")
    public ResponseEntity<List<LotResponse>> myLots(@AuthenticationPrincipal User user,
                                                     @RequestParam(required = false) LotStatus status) {
        return ResponseEntity.ok(lotService.getMyLots(user, status));
    }

    @GetMapping
    public ResponseEntity<Page<LotResponse>> list(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) String sortBy,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(lotService.getActiveLots(new LotFilterRequest(categoryId, minPrice, maxPrice, sortBy), page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<LotResponse> getOne(@PathVariable Long id) {
        return ResponseEntity.ok(lotService.getLot(id));
    }

    @GetMapping("/{id}/bids")
    public ResponseEntity<Page<BidResponse>> getBids(@PathVariable Long id,
                                                      @RequestParam(defaultValue = "0") int page,
                                                      @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(bidService.getLotBids(id, page, size));
    }

    @PostMapping("/{id}/bids")
    public ResponseEntity<BidResponse> placeBid(@PathVariable Long id,
                                                 @RequestBody PlaceBidRequest request,
                                                 @AuthenticationPrincipal User user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bidService.placeBid(id, request, user));
    }

    @PostMapping("/{id}/watch")
    public ResponseEntity<Map<String, String>> watch(@PathVariable Long id,
                                                      @AuthenticationPrincipal User user) {
        lotService.watchLot(id, user);
        return ResponseEntity.ok(Map.of("message", "Subscribed to lot " + id));
    }

    @GetMapping("/{id}/result")
    public ResponseEntity<?> getResult(@PathVariable Long id) {
        return ResponseEntity.ok(bidService.getLotResult(id));
    }
}
