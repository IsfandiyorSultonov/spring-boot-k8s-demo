# k8s Configuration Review & Learning Plan

Review of the manifests in `k8s/` (config, depl, statefulset, svc), ranked by importance, plus a suggested
step-by-step learning path for improving them.

## Findings

### 1. Password sitting in a ConfigMap (highest priority)

`k8s/config/postgres-configmap.yaml` stores `POSTGRES_PASSWORD` as plain data, and
`k8s/statefulset/postgres-db.yaml` hardcodes the same password again inline. ConfigMaps are not protected —
anyone with `kubectl describe configmap` or `get -o yaml` access sees it in plaintext, and it's not even
base64-obscured like a Secret.

Fix: split into two objects:
- ConfigMap: `POSTGRES_HOST`, `POSTGRES_PORT`, `POSTGRES_DB`, `POSTGRES_USER` (non-sensitive)
- Secret (`type: Opaque`, `stringData` for readability while authoring): `POSTGRES_PASSWORD`

### 2. Same credentials duplicated in two places

The Deployment pulls DB env vars from the ConfigMap via `envFrom`, but the StatefulSet still hardcodes
`POSTGRES_DB` / `POSTGRES_USER` / `POSTGRES_PASSWORD` as literal env values. If the DB name or password ever
changes, both files need manual edits kept in sync — exactly what ConfigMaps/Secrets exist to prevent.

Fix: StatefulSet should use the same `envFrom: configMapRef` (+ `secretKeyRef` for the password) as the
Deployment.

### 3. No resource requests/limits anywhere

Neither the app Deployment nor the Postgres StatefulSet sets `resources.requests`/`limits`. Without these, a
runaway pod can starve the node, and the scheduler can't make good placement decisions.

### 4. No liveness/readiness probes

Neither container has probes.
- Postgres: a simple `exec` probe running `pg_isready` is the standard pattern.
- Spring Boot app: needs Actuator's health endpoint — `spring-boot-starter-actuator` isn't in `pom.xml` yet,
  so this is blocked on adding that dependency first.

### 5. Already correct — worth keeping

`PGDATA` is set to `/var/lib/postgresql/data/pgdata` while the volume mounts at
`/var/lib/postgresql/data`. That's the correct trick to avoid Postgres tripping over the `lost+found`
directory Kubernetes creates at the mount root.

### 6. Minor/cosmetic

- ConfigMap values use single quotes, StatefulSet uses double quotes — harmless, but pick one convention.
- `spring-boot-svc` is `type: LoadBalancer` — fine on a cloud provider, but on minikube/kind you'll need
  `minikube tunnel` (or switch to `NodePort`) to actually reach it.

## Suggested learning path

1. **Secrets** — fix findings #1/#2. Highest-value lesson to apply right now since the exact scenario
   (a password living somewhere it shouldn't) is what motivates Secrets existing.
2. **Probes** — add `spring-boot-starter-actuator`, expose `/actuator/health`, wire up liveness/readiness on
   the Deployment; add a `pg_isready` exec probe on the StatefulSet.
3. **Resource requests/limits** — small addition, builds the habit early.
4. **Ingress** — once past LoadBalancer/NodePort, typical next step for routing.
