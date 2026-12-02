package uz.learn.k8s.demo.caching.dto;

/**
 * {@code elementCountInMemory} is {@code null} when the cache provider doesn't report it -
 * Hibernate's own sentinel for "not supported" ({@code CacheRegionStatistics#NO_EXTENDED_STAT_SUPPORT_RETURN},
 * which Caffeine's JCache adapter returns) is mapped to {@code null} here instead of leaking a
 * confusing {@code Long.MIN_VALUE} into the JSON response.
 */
public record CacheRegionSnapshot(String regionName, long hitCount, long missCount, long putCount, Long elementCountInMemory) {
}
