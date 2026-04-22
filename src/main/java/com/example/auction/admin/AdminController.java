package com.example.auction.admin;

import com.example.auction.auction.AuctionResultRepository;
import com.example.auction.bid.BidRepository;
import com.example.auction.exception.AuctionException;
import com.example.auction.lot.CategoryService;
import com.example.auction.lot.LotRepository;
import com.example.auction.lot.LotService;
import com.example.auction.lot.domain.Category;
import com.example.auction.lot.domain.Lot;
import com.example.auction.lot.domain.LotStatus;
import com.example.auction.lot.dto.LotResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminController {

    private final LotRepository lotRepository;
    private final LotService lotService;
    private final BidRepository bidRepository;
    private final CategoryService categoryService;

    @GetMapping("/lots")
    public ResponseEntity<Page<LotResponse>> getAllLots(
            @RequestParam(required = false) LotStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Page<Lot> lots = status != null
                ? lotRepository.findAll((root, q, cb) -> cb.equal(root.get("status"), status),
                        PageRequest.of(page, size, Sort.by("createdAt").descending()))
                : lotRepository.findAll(PageRequest.of(page, size, Sort.by("createdAt").descending()));
        return ResponseEntity.ok(lots.map(lotService::toResponse));
    }

    @PutMapping("/lots/{id}/cancel")
    public ResponseEntity<LotResponse> forceCancelLot(@PathVariable Long id) {
        Lot lot = lotRepository.findById(id)
                .orElseThrow(() -> new AuctionException("Lot not found", HttpStatus.NOT_FOUND));
        if (lot.getStatus() == LotStatus.COMPLETED) {
            throw new AuctionException("Cannot cancel completed auction", HttpStatus.BAD_REQUEST);
        }
        lot.setStatus(LotStatus.CANCELLED);
        return ResponseEntity.ok(lotService.toResponse(lotRepository.save(lot)));
    }

    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getStats() {
        long total = lotRepository.count();
        long active = lotRepository.findByStatusAndEndAtBefore(LotStatus.ACTIVE, java.time.LocalDateTime.now().plusYears(100)).size();
        long totalBids = bidRepository.count();
        return ResponseEntity.ok(Map.of(
                "totalLots", total,
                "activeLots", active,
                "totalBids", totalBids
        ));
    }

    @PostMapping("/categories")
    public ResponseEntity<Category> createCategory(@RequestBody Map<String, Object> body) {
        String name = (String) body.get("name");
        Long parentId = body.get("parentId") != null ? Long.valueOf(body.get("parentId").toString()) : null;
        return ResponseEntity.status(HttpStatus.CREATED).body(categoryService.create(name, parentId));
    }

    @DeleteMapping("/categories/{id}")
    public ResponseEntity<Void> deleteCategory(@PathVariable Long id) {
        categoryService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
