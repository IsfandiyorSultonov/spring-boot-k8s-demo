# `@Transactional` interview prep sandbox

A live set of `@Transactional` interview questions, junior → senior, each backed by a
runnable endpoint in this app so you can see the real behavior against a real Postgres
database instead of just reading about it.

**All the demo code lives in `uz.learn.k8s.demo.transactional`** (entity, repository,
service, collaborator bean, controller) plus one migration,
[`V20261202_1000__create_demo_accounts.sql`](../src/main/resources/db/migration/V20261202_1000__create_demo_accounts.sql).
It is a self-contained learning scratchpad — nothing in the real `User` CRUD code
depends on it. To remove it later: delete the `uz/learn/k8s/demo` package, delete that
migration file, and drop the `demo_accounts` table (or just wipe your local Postgres
volume).

## Running it

```bash
docker compose up -d
./mvnw spring-boot:run
```

Every endpoint below is a `POST` under `/api/v1/demo/transactional/...` and returns a
small JSON body: `{"scenario": "...", "persisted": true|false, "explanation": "..."}`.
Each call creates its own fresh row(s) (random owner name), so you can run any of them
repeatedly without resetting the database.

---

## Junior

### Q1. What does `@Transactional(readOnly = true)` actually do, and why is it usually put at the class level with per-method overrides?

**Answer:** `readOnly = true` is a *hint*, not a hard guarantee enforced by the
database driver. For Spring + Hibernate specifically, it does two concrete things:
it tells Hibernate to mark loaded entities read-only (skip dirty checking) and puts
the session's flush mode to manual/never-auto-flush, and it can let some JDBC
drivers/connection pools apply read-only optimizations (e.g. routing to a replica,
skipping transaction log overhead). The common convention is `@Transactional(readOnly
= true)` on the service class (since most methods are reads) with `@Transactional`
(read-write) overridden on the handful of write methods — see the real
[`UserServiceImpl`](../src/main/java/uz/learn/k8s/service/impl/UserServiceImpl.java)
in this repo: the class is annotated `@Transactional(readOnly = true)` and only
`create`, `update`, and `delete` carry a plain `@Transactional` override.

**Observe it:** no new demo code needed — use the real app. Start it with transaction
logging turned up and watch the log line Spring prints for each call:

```bash
LOGGING_LEVEL_ORG_SPRINGFRAMEWORK_TRANSACTION=TRACE ./mvnw spring-boot:run
```

```bash
curl -X POST http://localhost:8080/api/v1/users -H 'Content-Type: application/json' \
  -d '{"name":"Ada","email":"ada@example.com"}'   # calls create() -> readOnly=false in the log
curl http://localhost:8080/api/v1/users           # calls findAll() -> readOnly=true in the log
```

### Q2. If a method is `@Transactional(readOnly = true)` and mutates a loaded entity with a setter but never calls `save()`, does the change get persisted? What if the same method is read-write instead?

**Answer:** No — in a read-write transaction, a managed entity is dirty-checked and
auto-flushed at commit, so a bare setter call is enough; `save()` isn't actually
required for an already-managed entity. In a `readOnly = true` transaction, Hibernate
puts the session into a non-flushing mode, so the exact same setter call is silently
dropped — no `UPDATE` is ever issued, and there's no exception to tell you it didn't
happen.

**Observe it:**

```bash
curl -X POST http://localhost:8080/api/v1/demo/transactional/readonly-mutation
# -> {"scenario":"readonly-mutation","persisted":false, ...}

curl -X POST http://localhost:8080/api/v1/demo/transactional/writable-mutation
# -> {"scenario":"writable-mutation","persisted":true, ...}
```

Code: `TransactionalDemoServiceImpl#readOnlyMutationIsDropped` /
`#writableMutationIsPersisted`.

---

## Mid-level

### Q3. Does Spring roll back a transaction for every exception thrown out of an `@Transactional` method?

**Answer:** No. Spring's default rollback rule only covers unchecked exceptions
(`RuntimeException` and `Error`); a checked exception (one that extends `Exception`
but not `RuntimeException`) escaping an `@Transactional` method does **not** trigger a
rollback by default — the transaction commits. To roll back on a checked exception too,
you must say so explicitly: `@Transactional(rollbackFor = SomeCheckedException.class)`.

**Observe it:**

```bash
curl -X POST http://localhost:8080/api/v1/demo/transactional/checked-exception
# -> persisted:true  (checked DemoCheckedException thrown after save -> commits anyway)

curl -X POST http://localhost:8080/api/v1/demo/transactional/unchecked-exception
# -> persisted:false (unchecked IllegalStateException thrown after save -> rolls back)
```

Code: `TransactionalDemoServiceImpl#checkedExceptionDoesNotRollBack` /
`#uncheckedExceptionRollsBack`, and the intentionally-checked
[`DemoCheckedException`](../src/main/java/uz/learn/k8s/demo/transactional/exception/DemoCheckedException.java).

### Q4. What's the difference between `Propagation.REQUIRED` (the default) and `Propagation.REQUIRES_NEW`?

**Answer:** `REQUIRED` joins the caller's existing transaction if there is one (or
starts one if not) — there's only ever one physical transaction, so if the outer
method later fails, everything the inner method did is rolled back too. `REQUIRES_NEW`
always suspends any existing transaction and starts a brand-new, independent one; that
inner transaction commits or rolls back entirely on its own, so it survives even if the
outer transaction later fails. This is the classic "I want to always write an audit
log entry no matter what happens afterward" pattern.

**Observe it:**

```bash
curl -X POST http://localhost:8080/api/v1/demo/transactional/propagation/required
# -> persisted:false (inner save joins the outer tx, outer throws -> both roll back)

curl -X POST http://localhost:8080/api/v1/demo/transactional/propagation/requires-new
# -> persisted:true  (inner save commits independently before outer throws)
```

Code: `TransactionalDemoServiceImpl#propagationRequiredRollsBackTogether` /
`#propagationRequiresNewSurvivesOuterRollback`, calling into the separate
[`TransactionalDemoCollaborator`](../src/main/java/uz/learn/k8s/demo/transactional/service/impl/TransactionalDemoCollaborator.java)
bean (it has to be a different Spring bean — see Q5 for why that matters).

---

## Senior

### Q5. If method `a()` calls `this.b()` in the same class, and `b()` is `@Transactional`, does calling `a()` from outside start/join a transaction for `b()`?

**Answer:** No, if `a()` itself isn't `@Transactional` — and this is the classic
self-invocation gotcha. Spring's `@Transactional` is implemented with a runtime proxy
(AOP) wrapped around the bean. Calling `someOtherBean.b()` goes through that proxy and
the advice runs. Calling `this.b()` (or just `b()`) from inside the same class
*bypasses the proxy entirely* — it's a plain Java method call on the raw object — so
the `@Transactional` annotation on `b()` has no effect at all in that call path. The
fix is either to inject the bean into itself (self-injection) and call through that
reference, or — much more simply — to put the two methods in different beans.

**Observe it:**

```bash
curl -X POST http://localhost:8080/api/v1/demo/transactional/self-invocation
# -> persisted:true  (saveAndFailTransactional() called via "this." -> no transaction at all,
#                      the insert autocommits before the exception is thrown)

curl -X POST http://localhost:8080/api/v1/demo/transactional/proxy-invocation
# -> persisted:false (the exact same method, called through the Spring-injected bean
#                      this time -> the proxy applies @Transactional correctly)
```

Code: `TransactionalDemoServiceImpl#selfInvocationBypassesProxy` (self-invocation) vs.
the controller calling `transactionalDemoService.saveAndFailTransactional(...)`
directly (proxy-invocation) — both wrap the identical
`saveAndFailTransactional` method.

### Q6. Why does putting `@Transactional` on a `private` method not work?

**Answer:** Same root cause as Q5, but you don't even need self-invocation to see it:
Spring creates the transactional proxy either as a JDK dynamic proxy (interface-based)
or a CGLIB subclass. Either way, the proxy can only intercept calls to methods it can
see and override — `private` methods aren't visible to a subclass and can't be
overridden, so Spring can't even generate advice for them in the first place. The
annotation is simply ignored, silently, with no warning at startup.

**Observe it:**

```bash
curl -X POST http://localhost:8080/api/v1/demo/transactional/private-method
# -> persisted:true (the @Transactional private method's insert autocommits,
#                      the thrown exception has no transaction to roll back)
```

Code: `TransactionalDemoServiceImpl#doSaveAndFail` (private, `@Transactional`), invoked
via `privateMethodIsSilentlyIgnored` → `invokePrivateTransactionalSave`.

### Q7. An outer `@Transactional` method calls another `@Transactional` method (different bean, same propagation `REQUIRED`) which throws and is caught by the outer method. The outer method then does more work and returns normally. Does it commit?

**Answer:** No — and the failure mode here is `UnexpectedRollbackException`, thrown
*by the outer method's own commit*, not by the inner call. When the inner
`@Transactional` method's proxy sees the `RuntimeException` propagate out, it marks
the shared physical transaction **rollback-only** before rethrowing — even though it
didn't start that transaction and has no authority to actually roll it back itself.
Catching the exception in the outer method doesn't undo that flag. When the outer
method finishes and its proxy tries to `commit()`, the transaction manager sees the
rollback-only flag, rolls back for real, and throws `UnexpectedRollbackException`
instead of committing — surprising the outer method, which thought it had handled the
failure. The practical lesson: once any participant in a shared transaction has seen
an exception matching the rollback rule, that transaction is doomed, no matter what
any `try/catch` further up does; you need `REQUIRES_NEW` (Q4) if the inner failure
must not poison the outer transaction.

**Observe it:**

```bash
curl -X POST http://localhost:8080/api/v1/demo/transactional/rollback-only
# -> persisted:false, explanation mentions UnexpectedRollbackException;
#    neither the inner nor the outer row (that was saved *after* the catch) exists
```

Code: `TransactionalDemoServiceImpl#unexpectedRollbackAfterOuterCatchesInner` (catches
the inner `RuntimeException` from `TransactionalDemoCollaborator#saveThenFail` and
tries to continue) and `TransactionalDemoController#rollbackOnly` (catches the
`UnexpectedRollbackException` that surfaces at the outer method's commit).

---

## Endpoint quick reference

| # | Endpoint | Expect |
|---|---|---|
| Q1 | n/a — use real `/api/v1/users` endpoints with `TRACE` transaction logging | log lines show `readOnly=true/false` per method |
| Q2 | `POST /api/v1/demo/transactional/readonly-mutation` | `persisted:false` |
| Q2 | `POST /api/v1/demo/transactional/writable-mutation` | `persisted:true` |
| Q3 | `POST /api/v1/demo/transactional/checked-exception` | `persisted:true` |
| Q3 | `POST /api/v1/demo/transactional/unchecked-exception` | `persisted:false` |
| Q4 | `POST /api/v1/demo/transactional/propagation/required` | `persisted:false` |
| Q4 | `POST /api/v1/demo/transactional/propagation/requires-new` | `persisted:true` |
| Q5 | `POST /api/v1/demo/transactional/self-invocation` | `persisted:true` |
| Q5 | `POST /api/v1/demo/transactional/proxy-invocation` | `persisted:false` |
| Q6 | `POST /api/v1/demo/transactional/private-method` | `persisted:true` |
| Q7 | `POST /api/v1/demo/transactional/rollback-only` | `persisted:false` (+ `UnexpectedRollbackException` mentioned) |
