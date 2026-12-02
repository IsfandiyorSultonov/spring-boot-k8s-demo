package uz.learn.k8s.demo.caching.service;

import java.math.BigDecimal;
import java.util.UUID;
import uz.learn.k8s.demo.caching.dto.CacheDemoResult;
import uz.learn.k8s.demo.caching.dto.CacheStatisticsSnapshot;
import uz.learn.k8s.demo.caching.dto.SeedProductResult;

public interface CachingDemoService {

    SeedProductResult seedProduct(String category, BigDecimal price);

    void evictFromSecondLevelCache(UUID id);

    CacheDemoResult demonstrateL1SessionCache(UUID id);

    CacheDemoResult loadById(UUID id);

    CacheDemoResult queryByCategory(String category);

    CacheStatisticsSnapshot currentStatistics();

    void resetStatistics();
}
