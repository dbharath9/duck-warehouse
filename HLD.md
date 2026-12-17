# Duck Store: High-Level Design (HLD)

| | |
|---|---|
| Version | 0.3 (draft): modular monolith |
| Date | 2026-12-15 |
| Scope | Warehouse module (API + UI) and Store module (order-pricing API) |
| Companion docs | `DB-DESIGN.md` (schema + MyBatis), `DECISIONS.md` (decision log) |

Diagrams use Mermaid and render on GitHub and in IntelliJ / VS Code (with a Mermaid plugin).

---

## 1. Purpose and scope

The system lets warehouse staff manage rubber-duck stock through a web UI. It also exposes one REST endpoint that quotes the full price of an order, including packaging and shipping.

**In scope**
- Warehouse: list (sorted by quantity), add (with merge), edit (price and quantity only), logical delete. UI + REST API.
- Store: `POST /api/store/quotes` returning package type, protections, total and an itemised breakdown. API only.

**Out of scope (deliberately)**
- A store UI, authentication, payments, stock reservation, multi-currency, admin-configurable rules.
- Distributed-system infrastructure (gateway, service discovery, config server, broker). Section 14 explains when the modules would become services.

---

## 2. Architecture style: modular monolith

**One Spring Boot application, one MySQL database, two business modules with enforced boundaries.**

| Concern | Microservices (considered) | Modular monolith (chosen) |
|---|---|---|
| Fit to the brief | Brief has 2 small modules and explicitly penalises overengineering | Matches the size of the problem |
| Separation of concerns | Enforced by the network | Enforced by packages, a public module API, and ArchUnit tests |
| Store → warehouse call | HTTP + timeouts + circuit breaker + contract tests | A Java interface call, in-process |
| Failure modes | Partial failure, 503s, contract drift | One process: up or down |
| Reviewer setup | 3+ JVMs, gateway, healthcheck ordering | `docker compose up` → app + MySQL |
| Cost to split later | n/a | Low: the boundary is already an interface (section 13) |

The architect's argument: **draw the boundaries now, pay for distribution only when there is a reason** (independent scaling, separate teams, different release cadence). None of those exist in this exercise.

---

## 3. Quality goals (what drives the design)

| Priority | Quality goal | How the design meets it |
|---|---|---|
| 1 | **Correctness under concurrency** | Merge invariant enforced by a DB unique key + atomic upsert; safe across threads and app replicas |
| 2 | **Money correct to the cent** | `DECIMAL(10,2)` storage, `BigDecimal` with `HALF_UP` per line, total = sum of lines |
| 3 | **Separation of concerns** | Warehouse and store are separate modules; store sees warehouse only through `WarehouseQuery`; pricing/packaging are framework-free Java |
| 4 | **Testability** | Pure domain → plain JUnit. Real MySQL via Testcontainers. Module boundaries verified by ArchUnit |
| 5 | **Simplicity** | One deployable, one database, no network hops inside the system |
| 6 | **Runs on a clean machine** | `docker compose up --build` builds and starts app + MySQL (+ web); no local JDK needed |

---

## 4. System context

```mermaid
flowchart LR
    staff([Warehouse staff]) -- browser --> web[Duck Warehouse Web App<br/>React SPA]
    client([Store client / API consumer]) -- REST JSON --> app
    web -- REST JSON --> app[Duck Store App<br/>Spring Boot]
    app -- SQL --> db[(MySQL 8)]
```

| Actor | Uses | Purpose |
|---|---|---|
| Warehouse staff | Web app | Maintain duck stock |
| Store client (e.g. a checkout service, or a reviewer with curl/Postman) | REST API | Get an order quote |

---

## 5. Container and module view

```mermaid
flowchart TB
    SPA[React SPA<br/>Vite + TS<br/>:5173]
    EXT([API client])

    subgraph APP["duck-store-app (one Spring Boot process, :8080)"]
        direction TB
        subgraph WH["warehouse module"]
            WHAPI[web: DuckController<br/>/api/ducks]
            WHSVC[application: DuckService]
            WHQ[api: WarehouseQuery<br/>public interface]
            WHPER[persistence: DuckMapper<br/>MyBatis]
        end
        subgraph ST["store module"]
            STAPI[web: QuoteController<br/>/api/store/quotes]
            STSVC[application: QuoteService]
            STDOM[domain: packaging + pricing<br/>plain Java]
        end
        SHARED[shared: ProblemDetail handler,<br/>common types]
    end

    DB[(MySQL 8<br/>schema: duckstore)]

    SPA --> WHAPI
    EXT --> STAPI
    WHAPI --> WHSVC --> WHPER --> DB
    WHQ --> WHSVC
    STAPI --> STSVC --> STDOM
    STSVC -- "in-process call" --> WHQ
```

| Container | Technology | Responsibility |
|---|---|---|
| duck-store-app | Spring Boot 4.1, Spring Web MVC, MyBatis 4.1, Flyway, Java 21 | All backend behaviour, split into modules |
| web | React 18, Vite, TypeScript | Warehouse screens only |
| MySQL | MySQL 8.0.20+ | Persistence; tables owned by the warehouse module |

### Module boundary rules (enforced by ArchUnit tests)

1. **Packages:** `com.duckstore.warehouse..`, `com.duckstore.store..`, `com.duckstore.shared..`.
2. The **store module may depend only on `com.duckstore.warehouse.api`** (the `WarehouseQuery` interface plus the shared `Color`, `Size` and `StockLot` types). It may not touch warehouse services, mappers or tables.
3. **Warehouse never depends on store.**
4. `store.domain` has **no Spring, MyBatis or servlet imports**.
5. Only `warehouse.persistence` uses MyBatis; only the warehouse module's migrations touch its tables.

These rules give the separation a microservice would give, but checked at build time instead of over the network.

---

## 6. Component view

### 6.1 Warehouse module

```mermaid
flowchart LR
    DC[DuckController<br/>/api/ducks] --> DS[DuckService]
    WQ[WarehouseQuery<br/>public API] --> DS
    DS --> DM[DuckMapper<br/>MyBatis XML SQL<br/>+ atomic upsert]
    DM --> DB[(MySQL)]
```

| Component | Responsibility |
|---|---|
| DuckController | HTTP mapping, `@Valid` DTOs, sort params |
| DuckService | Use cases: list, add-or-merge, edit, delete; maps persistence results to domain errors |
| WarehouseQuery (public interface) | `List<StockLot> findAvailableLots(Color, Size)`: the module's only outward-facing API |
| DuckMapper (MyBatis) | Explicit SQL: atomic upsert, versioned update, soft delete, lot query. See `DB-DESIGN.md` |

### 6.2 Store module

```mermaid
flowchart LR
    QC[QuoteController] --> QS[QuoteService<br/>orchestrator]
    QS --> WQ[WarehouseQuery<br/>from warehouse.api]
    QS --> LA[LotAllocator<br/>cheapest-first]
    QS --> PK[Packaging domain]
    QS --> PR[Pricing domain]

    subgraph "Packaging (plain Java)"
        PK --> PP[PackagingPolicy<br/>EnumMap Size → Material]
        PK --> PS[ProtectionStrategy<br/>Air / Land / Sea]
    end

    subgraph "Pricing (plain Java)"
        PR --> PL[PricingPipeline]
        PL --> R1[VolumeDiscountRule]
        PL --> R2[PackageAdjustmentRule]
        PL --> R3[CountryTaxRule]
        PL --> R4[ShippingChargeRule]
    end
```

| Component | Responsibility |
|---|---|
| QuoteController | HTTP mapping and validation of the order request |
| QuoteService | Orchestrates: fetch lots → allocate → package → price → response |
| LotAllocator | Splits the order quantity across lots, cheapest first; throws `InsufficientStock` |
| PackagingPolicy / ProtectionStrategy | Material by size; protections by (mode, material) |
| PricingPipeline + rules | Ordered list of `PricingRule`s producing breakdown lines |

---

## 7. Key runtime flows

### 7.1 Add duck (merge under concurrency)

```mermaid
sequenceDiagram
    autonumber
    participant A as Client A
    participant B as Client B
    participant APP as DuckService
    participant DB as MySQL

    par same duck, same moment
        A->>APP: POST /api/ducks {Red, Large, 10.00, qty 5}
        APP->>DB: INSERT … ON DUPLICATE KEY UPDATE quantity = quantity + 5
    and
        B->>APP: POST /api/ducks {Red, Large, 10.00, qty 7}
        APP->>DB: INSERT … ON DUPLICATE KEY UPDATE quantity = quantity + 7
    end
    Note over DB: Unique key (color, size, price, active_key)<br/>serialises both statements on one row
    DB-->>APP: affected rows 1 (inserted) / 2 (merged)
    APP-->>A: 201 Created
    APP-->>B: 200 OK {merged: true}
    Note over DB: Result: one row, quantity 12
```

- `active_key` is a generated column: `1` when active, `NULL` when deleted. NULLs never collide, so deleted ducks are excluded from uniqueness.
- Because the database holds the invariant, it stays correct with several app replicas behind a load balancer. An in-JVM lock would not.

### 7.2 Edit duck (optimistic locking)

```mermaid
sequenceDiagram
    participant UI
    participant APP as DuckService
    participant DB as MySQL
    UI->>APP: PATCH /api/ducks/7 {price, quantity, version: 3}
    APP->>DB: UPDATE ducks SET price=?, quantity=?, version=version+1<br/>WHERE id=7 AND version=3 AND deleted=0
    alt 1 row updated
        APP-->>UI: 200 OK (version 4)
    else 0 rows and the row still exists (stale version)
        APP-->>UI: 409 Conflict (reload)
    else unique key hit (DuplicateKeyException)
        APP-->>UI: 409 Conflict (duplicate duck)
    else missing or deleted
        APP-->>UI: 404
    end
```

### 7.3 Delete duck

`DELETE /api/ducks/{id}` → `UPDATE ducks SET deleted = 1, version = version + 1 WHERE id = ? AND deleted = 0` → 204. A repeat call is also 204 (idempotent). `active_key` becomes NULL, so the same color/size/price can be added again as a new record.

### 7.4 Quote an order (in-process, across modules)

```mermaid
sequenceDiagram
    autonumber
    participant C as Client
    participant QC as QuoteController
    participant QS as QuoteService
    participant WQ as WarehouseQuery
    participant DB as MySQL

    C->>QC: POST /api/store/quotes {color, size, qty, country, mode}
    QC->>QC: validate request
    QC->>QS: quote(order)
    QS->>WQ: findAvailableLots(Red, Large)
    WQ->>DB: SELECT price, quantity … WHERE active ORDER BY price
    DB-->>WQ: lots
    WQ-->>QS: [StockLot(10.00, 400), …]
    QS->>QS: allocate cheapest-first (or 422 InsufficientStock)
    QS->>QS: packaging → material + protections
    QS->>QS: pricing pipeline → breakdown + total
    QS-->>QC: Quote
    QC-->>C: 200 quote
```

The quote is read-only and does not reserve stock (decision D5), so it runs in a read-only transaction.

---

## 8. Domain design details (store module)

### 8.1 Packaging

| Input | Rule | Output |
|---|---|---|
| Size XLarge / Large | lookup | WOOD |
| Size Medium | lookup | CARDBOARD |
| Size Small / XSmall | lookup | PLASTIC |
| Air + WOOD/CARDBOARD | AirProtection | POLYSTYRENE_BALLS |
| Air + PLASTIC | AirProtection | BUBBLE_WRAP_BAGS |
| Land + any | LandProtection | POLYSTYRENE_BALLS |
| Sea + any | SeaProtection | MOISTURE_ABSORBING_BEADS, BUBBLE_WRAP_BAGS |

Pattern: an **`EnumMap` lookup** for material and a **Strategy** per shipping mode (`Map<ShippingMode, ProtectionStrategy>`). There are no nested conditionals.

### 8.2 Pricing pipeline

```mermaid
flowchart LR
    S[Subtotal<br/>Σ lot qty × price] --> V{qty > 100?}
    V -- yes --> V1[−20%]
    V -- no --> P
    V1 --> P[Package<br/>wood +5% · plastic +10% · cardboard −1%]
    P --> T[Country<br/>US 18% · BO 13% · IN 19% · other 15%]
    T --> SH[Shipping<br/>Sea +400 · Land +10/unit · Air +30/unit<br/>air −15% if qty > 1000]
    SH --> TOT[Total = Σ rounded lines]
```

- Pattern: **Chain of Responsibility / pipeline**. `PricingRule { boolean applies(ctx); BreakdownLine apply(ctx, BigDecimal running); }`. The ordered rule list is built in one place.
- Percentage rules apply to the **running** subtotal in the order shown. Shipping is a flat charge added last and is not taxed (decision D1; the alternative reading is documented).
- Each line is `setScale(2, RoundingMode.HALF_UP)`. The total is the sum of rounded lines, so the breakdown always reconciles.
- Rates are small typed tables (`EnumMap`, `Map<String, BigDecimal>` with a default) inside the domain.

### 8.3 Money

`BigDecimal` everywhere, constructed from strings, never from `double`. JSON carries money as exact decimal numbers with two places (`5986.80`); `BigDecimal` serialises without float conversion. The brief lists Price as "Double"; the decision to use `DECIMAL`/`BigDecimal` is recorded in DECISIONS.md.

---

## 9. Data design

See **`DB-DESIGN.md`** for the full DDL, indexes, MyBatis mapper interface and XML.

```mermaid
erDiagram
    DUCKS {
        int id PK "auto-increment"
        enum color "Red, Green, Yellow, Black"
        enum size "XLarge, Large, Medium, Small, XSmall"
        decimal price "DECIMAL(10,2), > 0"
        int quantity ">= 0"
        boolean deleted "logical delete"
        int version "optimistic lock (WHERE version = ?)"
        tinyint active_key "GENERATED: IF(deleted, NULL, 1)"
        datetime created_at
        datetime updated_at
    }
```

- One schema, `duckstore`. The `ducks` table is **owned by the warehouse module**; the store module has no tables and no SQL.
- Migrations: Flyway, files under `db/migration/warehouse/` so ownership is visible.

---

## 10. API design summary

| Method | Path | Module | Success | Errors |
|---|---|---|---|---|
| GET | /api/ducks?sort=quantity&order=asc\|desc | warehouse | 200 | 400 |
| GET | /api/ducks/{id} | warehouse | 200 | 404 |
| POST | /api/ducks | warehouse | 201 created / 200 merged | 400 |
| PATCH | /api/ducks/{id} | warehouse | 200 | 400, 404, 409 |
| DELETE | /api/ducks/{id} | warehouse | 204 | 404 if it never existed |
| POST | /api/store/quotes | store | 200 | 400, 422 (insufficient stock / unknown duck) |

- Errors: Spring 6 `ProblemDetail` (`type`, `title`, `status`, `detail`, `errors[]`) from one shared `@RestControllerAdvice`.
- OpenAPI: springdoc (`/swagger-ui.html`).
- Validation: Jakarta Bean Validation on DTO records; unknown properties rejected on PATCH so `color`/`size` cannot be changed.

---

## 11. Cross-cutting concerns

| Concern | Approach |
|---|---|
| Validation | DTO records at the edge; invariants re-checked in the DB (defence in depth) |
| Error handling | Domain exceptions per module → one shared ProblemDetail handler |
| Transactions | Spring `@Transactional` in application services; single-statement writes; quotes read-only |
| Configuration | `application.yml` + environment variables; `.env.example` committed; no secrets in git |
| Logging | JSON logs with a request id (MDC filter) |
| Health | Spring Boot Actuator `/actuator/health` (includes DB), used by the Compose healthcheck |
| Security (basic) | CORS limited to the web origin; auth out of scope and stated in the README |
| Architecture rules | ArchUnit tests fail the build if a module boundary is crossed |

---

## 12. Deployment view (local / reviewer machine)

```mermaid
flowchart LR
    subgraph "docker compose"
        DB[(mysql:8<br/>:3306<br/>volume duckdata)]
        APP[duck-store-app<br/>:8080]
        WEB[web<br/>nginx :5173]
    end
    Dev([Reviewer browser]) --> WEB
    Dev -- curl/Postman --> APP
    WEB --> APP --> DB
```

- Multi-stage Dockerfile (Maven build → JRE 21 runtime), so the reviewer needs only Docker.
- `app` waits for `db` with `depends_on: condition: service_healthy`.
- Developer mode: `docker compose up db`, then `mvn spring-boot:run` and `npm run dev` in `web/`.
- CI: GitHub Actions runs `mvn -B verify` (unit, ArchUnit, Testcontainers integration) and `npm test`.

---

## 13. Key architecture decisions (summary)

| ID | Decision | Alternatives considered | Rationale |
|---|---|---|---|
| D1 | Sequential pricing pipeline; shipping added last, untaxed | All percentages on the base subtotal | Literal reading of an evolving "total cost"; documented with a worked example |
| D2 | DB enforces the merge (unique key + upsert) | `synchronized`/in-JVM lock; `SELECT … FOR UPDATE`; serializable tx | Correct across threads **and** app replicas; one statement |
| D3 | Generated `active_key` for partial uniqueness | Archive table | Keeps logical delete in one table as the brief requires |
| D4 | Cheapest-first lot allocation for quotes | Reject ambiguous; cheapest price only | Uses real stock; deterministic and explainable |
| D5 | Quote does not reserve stock | Decrement on quote | Brief says "order-pricing API"; reservation is a future extension |
| D6 | `BigDecimal` + `DECIMAL(10,2)`, money as exact JSON decimals | `double` as in the brief's table | "To the cent" correctness |
| D7 | Optimistic locking via a `version` column in the UPDATE's WHERE clause | Last write wins | Prevents silent lost updates |
| D8 | MyBatis instead of JPA | Spring Data JPA; plain JdbcClient | Key statements are MySQL-specific SQL anyway; explicit SQL is easier to review and reason about under concurrency |
| **D9** | **Modular monolith** (one Spring Boot app, warehouse + store modules) | Microservices (warehouse-service, store-service, gateway) | Brief is small and penalises overengineering; no need for independent scaling or deployment; removes network failure modes; boundaries still enforced (D10) |
| D10 | Boundaries enforced by a public module interface + ArchUnit | Convention only; Spring Modulith | Build-time proof of separation with one small dependency. Spring Modulith is a valid alternative if preferred |
| D11 | One MySQL schema, tables owned per module | Schema per module | Only one module has tables; ownership is shown by migration folders |

---

## 14. Evolution path: from modules to services (not built, discussed)

The boundary that a split would use already exists: **`WarehouseQuery`**.

1. **Trigger to split:** quotes need to scale separately, a separate team owns pricing, or release cadence diverges.
2. **Steps:**
   - Move `store` into its own Spring Boot app; keep the code unchanged.
   - Replace the in-process `WarehouseQuery` bean with an HTTP adapter (`RestClient`) implementing the same interface, adding timeout + circuit breaker.
   - Expose the warehouse side as `GET /internal/ducks/lots`.
   - Add a contract test for that endpoint; put a gateway in front if clients need one origin.
3. **What does not change:** the pricing and packaging domain, the database schema (store still has no tables), the merge invariant (still in MySQL).

Other future items: real orders with stock reservation (`UPDATE … SET quantity = quantity - ? WHERE quantity >= ?`) and idempotency keys; configurable rate tables with effective dates; caching of lots; OpenTelemetry tracing.

---

## 15. Risks

| Risk | Impact | Mitigation |
|---|---|---|
| Reviewers ask "why not microservices?" | Design discussion | D9 + section 14 show the deliberate choice and the split path |
| Module boundaries erode over time | Coupling | ArchUnit tests in CI |
| Reviewers expect a different pricing order | Totals differ | D1 documented with both readings; rule order in one place |
| Float rounding errors | Cents off | `BigDecimal`, string construction, tests to the cent |
| Concurrency bug slips through | Duplicate ducks | DB constraint plus a 50-request parallel integration test |
| Setup fails on the reviewer's machine | Can't run | Docker Compose, pinned versions, clean-clone dry run |
