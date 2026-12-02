package uz.learn.k8s.demo.caching.controller;

import java.math.BigDecimal;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uz.learn.k8s.demo.caching.dto.CacheDemoResult;
import uz.learn.k8s.demo.caching.dto.CacheStatisticsSnapshot;
import uz.learn.k8s.demo.caching.dto.SeedProductResult;
import uz.learn.k8s.demo.caching.service.CachingDemoService;

/**
 * Learning sandbox for Hibernate caching-level interview prep - see
 * {@code docs/hibernate-caching-interview-prep.md} for the question and expected answer behind
 * each endpoint below, and for the step-by-step curl flow (seed -> load/query twice -> stats).
 * This whole {@code uz.learn.k8s.demo} package, plus the {@code demo_cache_products} migration,
 * can be deleted without touching the real User CRUD code.
 */
@RestController
@RequestMapping("/api/v1/demo/caching")
@RequiredArgsConstructor
public class CachingDemoController {

    private final CachingDemoService cachingDemoService;

    @PostMapping("/products")
    public ResponseEntity<SeedProductResult> seedProduct(@RequestParam(defaultValue = "electronics") String category) {
        SeedProductResult result = cachingDemoService.seedProduct(category, new BigDecimal("19.99"));
        // seedProduct() has already returned here, so its transaction (and insert) is already
        // committed - only now is it safe to evict, see evictFromSecondLevelCache's own comment.
        cachingDemoService.evictFromSecondLevelCache(result.id());
        return ResponseEntity.ok(result);
    }

    @PostMapping("/products/{id}/l1-session-cache")
    public ResponseEntity<CacheDemoResult> l1SessionCache(@PathVariable UUID id) {
        return ResponseEntity.ok(cachingDemoService.demonstrateL1SessionCache(id));
    }

    @PostMapping("/products/{id}/load")
    public ResponseEntity<CacheDemoResult> loadById(@PathVariable UUID id) {
        return ResponseEntity.ok(cachingDemoService.loadById(id));
    }

    @PostMapping("/products/query-by-category")
    public ResponseEntity<CacheDemoResult> queryByCategory(@RequestParam String category) {
        return ResponseEntity.ok(cachingDemoService.queryByCategory(category));
    }

    @GetMapping("/stats")
    public ResponseEntity<CacheStatisticsSnapshot> stats() {
        return ResponseEntity.ok(cachingDemoService.currentStatistics());
    }

    @DeleteMapping("/stats")
    public ResponseEntity<Void> resetStats() {
        cachingDemoService.resetStatistics();
        return ResponseEntity.noContent().build();
    }
}
