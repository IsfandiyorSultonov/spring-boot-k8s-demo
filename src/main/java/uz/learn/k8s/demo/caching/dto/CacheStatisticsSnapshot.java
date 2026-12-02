package uz.learn.k8s.demo.caching.dto;

import java.util.List;

public record CacheStatisticsSnapshot(
        boolean statisticsEnabled,
        boolean secondLevelCacheEnabled,
        boolean queryCacheEnabled,
        String regionFactoryClass,
        String jCacheProviderClass,
        long sessionOpenCount,
        long entityLoadCount,
        long preparedStatementCount,
        long secondLevelCacheHitCount,
        long secondLevelCacheMissCount,
        long secondLevelCachePutCount,
        long queryCacheHitCount,
        long queryCacheMissCount,
        long queryCachePutCount,
        List<CacheRegionSnapshot> regions) {
}
