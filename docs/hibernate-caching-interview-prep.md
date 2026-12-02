# Hibernate caching levels interview prep sandbox

A companion to [`transactional-interview-prep.md`](transactional-interview-prep.md): live
questions about Hibernate's three caching levels (L1/session, L2/second-level, query cache),
each backed by a runnable endpoint, plus a `/stats` endpoint so you can see **what is
configured and how**, and watch the counters move in real time as you hit the other endpoints.

**All the demo code lives in `uz.learn.k8s.demo.caching`** (entity, repository, service,
controller) plus one migration,
[`V20261202_1100__create_demo_cache_products.sql`](../src/main/resources/db/migration/V20261202_1100__create_demo_cache_products.sql).
Self-contained — nothing in the real `User` CRUD code depends on it. To remove it later:
delete the `uz/learn/k8s/demo/caching` package, delete that migration, drop the `demo_cache_products`
table, and revert the three setup changes below.

## One-time setup this sandbox required

L2/query caching needs an actual cache provider on the classpath — Hibernate has no built-in
one anymore. Added:

- `pom.xml`: `org.hibernate.orm:hibernate-jcache` (Hibernate's JSR-107/JCache integration) +
  `com.github.ben-manes.caffeine:jcache` (Caffeine acting as the JCache provider - pure
  in-process, no external cache server).
- `application.yml`: `spring.jpa.open-in-view: false` (was implicitly `true`, which was also
  already flagged in the startup log as a warning to configure explicitly) - **this one matters
  for the demo itself**, not just hygiene: with open-in-view on, Spring keeps one shared
  Hibernate session open for an entire HTTP request, which would make every call in that
  request share the same L1 cache and hide the L2-across-sessions behavior this sandbox is
  trying to show.
- `application.yml`: `hibernate.generate_statistics: true` and the `hibernate.cache.*` /
  `hibernate.javax.cache.*` properties that turn on the L2 + query cache and point them at the
  Caffeine JCache provider.

## Running it

```bash
docker compose up -d
./mvnw spring-boot:run
```

## Q1 (junior). What is the Hibernate L1 (session) cache, and can you turn it off?

**Answer:** The L1 cache is just the persistence context itself — every entity Hibernate loads
or saves in a session is kept in an in-memory map keyed by id, for the lifetime of that session
(with Spring, that's normally the lifetime of one `@Transactional` method/one database
transaction). It's always on; there's no `use_first_level_cache` switch, because it's not an
add-on, it's how Hibernate tracks managed entities and does dirty checking at all. Loading the
same id twice in the same session returns the exact same Java object, with zero extra SQL.

**Observe it:**

```bash
PRODUCT_ID=$(curl -s -X POST 'http://localhost:8080/api/v1/demo/caching/products?category=l1-demo' | python3 -c "import sys,json;print(json.load(sys.stdin)['id'])")
curl -s -X POST "http://localhost:8080/api/v1/demo/caching/products/$PRODUCT_ID/l1-session-cache"
# -> sqlStatementCount: 0 for the second load in the same transaction
```

Code: `CachingDemoServiceImpl#demonstrateL1SessionCache`.

Bonus gotcha found while wiring this demo up: for a `READ_WRITE` `@Cache` entity, Hibernate can
also populate the L2 cache on **insert**, deferred until that transaction actually commits - not
only on a subsequent load. A naive version of this demo (load right after seeding, no eviction)
showed a false "0 SQL" on the very first load too, which looked like L1 but was actually an
already-warm L2 entry from the insert. Both `seedProduct`'s caller and this method explicitly
evict the entity from L2 first so the demo is deterministic - see the comments in
`CachingDemoServiceImpl` for exactly where.

## Q2 (mid). What is the L2 (second-level) cache, what has to be configured for it to exist at all, and how is it different from L1?

**Answer:** L1 is per-session and always on; L2 is a cache **shared across sessions** (and,
with a distributed provider, across JVMs), and it does **not** exist unless you explicitly wire
it up: a region factory (`hibernate.cache.region.factory_class`), an actual cache
implementation behind it (here: JCache + Caffeine), `hibernate.cache.use_second_level_cache =
true`, and — per entity — `@jakarta.persistence.Cacheable` plus Hibernate's own
`@org.hibernate.annotations.Cache(usage = ...)` (JPA's `@Cacheable` alone is not enough for
Hibernate to actually cache it). Once configured, a direct by-id lookup
(`EntityManager.find()` / `repository.findById()`) in a **brand-new session** for an entity
that was already loaded before is served from L2 — a cache hit — instead of hitting the
database again.

**Observe it** (two separate requests on purpose — see "one-time setup" above for why):

```bash
PRODUCT_ID=$(curl -s -X POST 'http://localhost:8080/api/v1/demo/caching/products?category=l2-demo' | python3 -c "import sys,json;print(json.load(sys.stdin)['id'])")
curl -s -X POST "http://localhost:8080/api/v1/demo/caching/products/$PRODUCT_ID/load"
# -> first call: secondLevelCacheMissCount:1, secondLevelCachePutCount:1, sqlStatementCount:1

curl -s -X POST "http://localhost:8080/api/v1/demo/caching/products/$PRODUCT_ID/load"
# -> second call, new session: secondLevelCacheHitCount:1, sqlStatementCount:0
```

Code: `CachingDemoServiceImpl#loadById`.

## Q3 (mid/senior). How is the query cache different from the L2 entity cache, and what do you have to remember to get it right?

**Answer:** The L2 entity cache only helps direct by-id lookups. A JPQL/HQL/Criteria query is a
different thing entirely — even with L2 fully configured, repeating the exact same query
re-runs the SQL every time *unless* that specific query is separately marked cacheable
(`@QueryHints(@QueryHint(name = "org.hibernate.cacheable", value = "true"))`, or
`setHint("org.hibernate.cacheable", true)` on a JPQL query). What actually gets cached is not
the entity data — it's the **list of matching ids** (plus a timestamp, for invalidation).
Hibernate still resolves each actual entity afterward through the L2 entity cache (or the
database, if it isn't there too) — this is the classic gotcha: enabling the query cache without
also enabling the entity's L2 cache barely helps, because you've only cached "which ids
matched," not "what's in them." It's also the easiest cache to get wrong in terms of staleness:
the query-cache region is invalidated whenever *any* row of the underlying table changes
(Hibernate tracks this per-table via an update-timestamps region), so a write-heavy table makes
its query cache nearly useless (constant invalidation).

**Observe it** (again, two separate requests):

```bash
curl -s -X POST 'http://localhost:8080/api/v1/demo/caching/products?category=query-cache-demo'
curl -s -X POST 'http://localhost:8080/api/v1/demo/caching/products?category=query-cache-demo'
curl -s -X POST 'http://localhost:8080/api/v1/demo/caching/products/query-by-category?category=query-cache-demo'
# -> first call: queryCacheMissCount:1, queryCachePutCount:1

curl -s -X POST 'http://localhost:8080/api/v1/demo/caching/products/query-by-category?category=query-cache-demo'
# -> second call: queryCacheHitCount:1, sqlStatementCount likely still 0-1 (ids resolved via L2, not a fresh query)
```

Code: `CachingDemoServiceImpl#queryByCategory`, `CacheDemoProductRepository#findByCategory`.

## Tracking it: "what cache level is this, and how is it configured?"

```bash
curl -s http://localhost:8080/api/v1/demo/caching/stats | python3 -m json.tool
```

Returns a live snapshot, e.g.:

```json
{
  "statisticsEnabled": true,
  "secondLevelCacheEnabled": true,
  "queryCacheEnabled": true,
  "regionFactoryClass": "org.hibernate.cache.jcache.internal.JCacheRegionFactory",
  "jCacheProviderClass": "com.github.benmanes.caffeine.jcache.spi.CaffeineCachingProvider",
  "sessionOpenCount": 7,
  "entityLoadCount": 3,
  "preparedStatementCount": 5,
  "secondLevelCacheHitCount": 1,
  "secondLevelCacheMissCount": 1,
  "secondLevelCachePutCount": 1,
  "queryCacheHitCount": 1,
  "queryCacheMissCount": 1,
  "queryCachePutCount": 1,
  "regions": [
    {"regionName": "cacheDemoProduct", "hitCount": 1, "missCount": 1, "putCount": 1, "elementCountInMemory": null}
  ]
}
```

`elementCountInMemory` is `null` for the Caffeine JCache provider - Hibernate's statistics API has
a slot for it, but not every cache provider reports it (Caffeine's JCache adapter doesn't), so
it's mapped from Hibernate's own "not supported" sentinel to `null` instead of leaking
`Long.MIN_VALUE` into the response.

- `regionFactoryClass` / `jCacheProviderClass` answer "what provider is actually wired in" —
  read straight from the live `SessionFactory`, not just echoed back from config, so it reflects
  reality even if a property was mistyped and silently ignored.
- `secondLevelCacheEnabled` / `queryCacheEnabled` are the authoritative Hibernate-side booleans
  (`SessionFactoryOptions`), not just "is the yaml property set to true."
- The cumulative counters (hit/miss/put, per overall cache type and per region) keep
  accumulating across every request to this app, including the real `/api/v1/users` endpoints -
  run any of the Q1-Q3 demos above, then call `/stats` again, and watch the numbers move.
- `DELETE /api/v1/demo/caching/stats` zeroes all counters (`Statistics#clear()`) if you want a
  clean baseline before a demo.

Code: `CachingDemoServiceImpl#currentStatistics` / `#resetStatistics`.

## Endpoint quick reference

| # | Endpoint | Expect |
|---|---|---|
| setup | `POST /api/v1/demo/caching/products?category=...` | `{"id": "...", "category": "..."}` |
| Q1 | `POST /api/v1/demo/caching/products/{id}/l1-session-cache` | second-load `sqlStatementCount:0` |
| Q2 | `POST /api/v1/demo/caching/products/{id}/load` (call twice) | 1st: L2 miss+put, SQL=1; 2nd: L2 hit, SQL=0 |
| Q3 | `POST /api/v1/demo/caching/products/query-by-category?category=...` (call twice) | 1st: query-cache miss+put; 2nd: query-cache hit |
| track | `GET /api/v1/demo/caching/stats` | config booleans + provider/region-factory class + live counters |
| reset | `DELETE /api/v1/demo/caching/stats` | 204, counters zeroed |
