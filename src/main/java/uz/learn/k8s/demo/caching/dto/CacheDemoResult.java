package uz.learn.k8s.demo.caching.dto;

public record CacheDemoResult(
        String scenario,
        long sqlStatementCount,
        long secondLevelCacheHitCount,
        long secondLevelCacheMissCount,
        long secondLevelCachePutCount,
        long queryCacheHitCount,
        long queryCacheMissCount,
        long queryCachePutCount,
        String explanation) {
}
