package uz.learn.k8s.demo.caching.service.impl;

import jakarta.persistence.EntityManagerFactory;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.hibernate.SessionFactory;
import org.hibernate.cache.spi.RegionFactory;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.stat.CacheRegionStatistics;
import org.hibernate.stat.Statistics;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.learn.k8s.demo.caching.dto.CacheDemoResult;
import uz.learn.k8s.demo.caching.dto.CacheRegionSnapshot;
import uz.learn.k8s.demo.caching.dto.CacheStatisticsSnapshot;
import uz.learn.k8s.demo.caching.dto.SeedProductResult;
import uz.learn.k8s.demo.caching.model.CacheDemoProductEntity;
import uz.learn.k8s.demo.caching.repository.CacheDemoProductRepository;
import uz.learn.k8s.demo.caching.service.CachingDemoService;

/**
 * Scratch service backing the Hibernate caching interview-prep sandbox - see
 * {@code docs/hibernate-caching-interview-prep.md} for the question/answer behind each method.
 * Not part of the real User CRUD domain.
 */
@Service
@RequiredArgsConstructor
public class CachingDemoServiceImpl implements CachingDemoService {

    private final CacheDemoProductRepository cacheDemoProductRepository;
    private final EntityManagerFactory entityManagerFactory;

    @Override
    @Transactional
    public SeedProductResult seedProduct(String category, BigDecimal price) {
        CacheDemoProductEntity saved = cacheDemoProductRepository.save(CacheDemoProductEntity.builder()
                .name("product-" + UUID.randomUUID())
                .category(category)
                .price(price)
                .build());
        return new SeedProductResult(saved.getId(), saved.getCategory());
    }

    @Override
    public void evictFromSecondLevelCache(UUID id) {
        // Separate, non-transactional call on purpose: for a READ_WRITE @Cache entity, Hibernate
        // defers the actual L2 cache PUT for an insert until AFTER that transaction commits, so
        // evicting from inside seedProduct's own transaction would run too early and do nothing.
        // Calling this afterward (seedProduct has already returned, so already committed)
        // reliably clears it, giving the L1/L2 demos a clean, deterministic miss first.
        entityManagerFactory.getCache().evict(CacheDemoProductEntity.class, id);
    }

    // Q: what does the L1 (session) cache do, and how is it different from L2?
    @Override
    @Transactional
    public CacheDemoResult demonstrateL1SessionCache(UUID id) {
        // Evict L2 first: Hibernate can also cache-put an entity on INSERT, so without this the
        // "first" load below could already be an L2 hit (from seedProduct's insert) instead of a
        // clean miss, which would hide the L1-vs-L2 distinction this demo is trying to show.
        entityManagerFactory.getCache().evict(CacheDemoProductEntity.class, id);

        Statistics statistics = sessionFactory().getStatistics();
        long sqlBefore = statistics.getPrepareStatementCount();
        long hitBefore = statistics.getSecondLevelCacheHitCount();

        cacheDemoProductRepository.findById(id).orElseThrow();
        long sqlAfterFirst = statistics.getPrepareStatementCount();
        // second findById in the SAME @Transactional method = same Hibernate Session = same
        // persistence context, so this is served by L1 without even consulting L2.
        cacheDemoProductRepository.findById(id).orElseThrow();
        long sqlAfterSecond = statistics.getPrepareStatementCount();

        long firstCallSql = sqlAfterFirst - sqlBefore;
        long secondCallSql = sqlAfterSecond - sqlAfterFirst;
        long hitCountForWholeMethod = statistics.getSecondLevelCacheHitCount() - hitBefore;
        return new CacheDemoResult("l1-session-cache", secondCallSql, hitCountForWholeMethod, 0, 0, 0, 0, 0,
                ("first findById() (L2 evicted just before, so this is a clean miss): %d SQL statement(s). "
                        + "Second findById() for the same id, in the SAME transaction/session: %d SQL "
                        + "statement(s), and secondLevelCacheHitCount for the WHOLE method stayed at %d. The "
                        + "second lookup wasn't an L2 hit either - it never even asked L2, because the entity "
                        + "was already managed in this session's persistence context (L1 - always on, never "
                        + "configured, scoped to one session/transaction).")
                                .formatted(firstCallSql, secondCallSql, hitCountForWholeMethod));
    }

    // Q: what does the L2 (second-level) cache do, and how do you observe it actually working?
    // Call this twice (two separate HTTP requests = two separate Hibernate sessions, since
    // spring.jpa.open-in-view is disabled) with the SAME id to see the miss-then-hit pair.
    @Override
    @Transactional(readOnly = true)
    public CacheDemoResult loadById(UUID id) {
        Statistics statistics = sessionFactory().getStatistics();
        long sqlBefore = statistics.getPrepareStatementCount();
        long hitBefore = statistics.getSecondLevelCacheHitCount();
        long missBefore = statistics.getSecondLevelCacheMissCount();
        long putBefore = statistics.getSecondLevelCachePutCount();

        cacheDemoProductRepository.findById(id).orElseThrow();

        long sqlCount = statistics.getPrepareStatementCount() - sqlBefore;
        long hitCount = statistics.getSecondLevelCacheHitCount() - hitBefore;
        long missCount = statistics.getSecondLevelCacheMissCount() - missBefore;
        long putCount = statistics.getSecondLevelCachePutCount() - putBefore;
        return new CacheDemoResult("l2-second-level-cache", sqlCount, hitCount, missCount, putCount, 0, 0, 0,
                hitCount > 0
                        ? "L2 CACHE HIT: served from the Caffeine-backed JCache region, 0 SQL statements."
                        : "L2 CACHE MISS: not in the region yet (or evicted) - loaded from the database and "
                                + "put into the L2 region for next time. Call this endpoint again with the "
                                + "same id to see the hit.");
    }

    // Q: what's different about the query cache compared to the L2 entity cache?
    // Call this twice (two separate HTTP requests) with the SAME category to see miss-then-hit.
    @Override
    @Transactional(readOnly = true)
    public CacheDemoResult queryByCategory(String category) {
        Statistics statistics = sessionFactory().getStatistics();
        long sqlBefore = statistics.getPrepareStatementCount();
        long hitBefore = statistics.getQueryCacheHitCount();
        long missBefore = statistics.getQueryCacheMissCount();
        long putBefore = statistics.getQueryCachePutCount();

        cacheDemoProductRepository.findByCategory(category);

        long sqlCount = statistics.getPrepareStatementCount() - sqlBefore;
        long hitCount = statistics.getQueryCacheHitCount() - hitBefore;
        long missCount = statistics.getQueryCacheMissCount() - missBefore;
        long putCount = statistics.getQueryCachePutCount() - putBefore;
        String explanation = hitCount > 0
                ? "QUERY CACHE HIT: the list of matching ids came from the query cache region, not a fresh "
                        + "query (sqlStatementCount=" + sqlCount + ") - Hibernate still resolves each actual "
                        + "entity through the L2 entity cache (or the database if that entity was evicted too)."
                : "QUERY CACHE MISS: ran the query against the database and cached its result (the list of "
                        + "matching ids, not the entity data itself) in the query results region.";
        return new CacheDemoResult("query-cache", sqlCount, 0, 0, 0, hitCount, missCount, putCount, explanation);
    }

    @Override
    public CacheStatisticsSnapshot currentStatistics() {
        SessionFactory factory = sessionFactory();
        Statistics statistics = factory.getStatistics();
        RegionFactory regionFactory = factory.unwrap(SessionFactoryImplementor.class)
                .getServiceRegistry()
                .getService(RegionFactory.class);
        // getCacheRegionStatistics() (not getDomainDataRegionStatistics()) works for both entity
        // regions AND the query-results region - the latter throws IllegalArgumentException from
        // the domain-data-only accessor.
        List<CacheRegionSnapshot> regions = Arrays.stream(statistics.getSecondLevelCacheRegionNames())
                .map(regionName -> toSnapshot(regionName, statistics.getCacheRegionStatistics(regionName)))
                .toList();
        return new CacheStatisticsSnapshot(
                factory.getSessionFactoryOptions().isStatisticsEnabled(),
                factory.getSessionFactoryOptions().isSecondLevelCacheEnabled(),
                factory.getSessionFactoryOptions().isQueryCacheEnabled(),
                regionFactory == null ? "none (L2 cache disabled)" : regionFactory.getClass().getName(),
                String.valueOf(entityManagerFactory.getProperties().get("hibernate.javax.cache.provider")),
                statistics.getSessionOpenCount(),
                statistics.getEntityLoadCount(),
                statistics.getPrepareStatementCount(),
                statistics.getSecondLevelCacheHitCount(),
                statistics.getSecondLevelCacheMissCount(),
                statistics.getSecondLevelCachePutCount(),
                statistics.getQueryCacheHitCount(),
                statistics.getQueryCacheMissCount(),
                statistics.getQueryCachePutCount(),
                regions);
    }

    @Override
    public void resetStatistics() {
        sessionFactory().getStatistics().clear();
    }

    private SessionFactory sessionFactory() {
        return entityManagerFactory.unwrap(SessionFactory.class);
    }

    private CacheRegionSnapshot toSnapshot(String regionName, CacheRegionStatistics regionStatistics) {
        long elementCount = regionStatistics.getElementCountInMemory();
        return new CacheRegionSnapshot(
                regionName,
                regionStatistics.getHitCount(),
                regionStatistics.getMissCount(),
                regionStatistics.getPutCount(),
                elementCount == CacheRegionStatistics.NO_EXTENDED_STAT_SUPPORT_RETURN ? null : elementCount);
    }
}
