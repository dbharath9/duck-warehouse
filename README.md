# Duck Store

A warehouse for rubber ducks (web UI + REST API) and an order-pricing API, built as a
**Spring Boot modular monolith** with **MyBatis**, **MySQL 8** and **React**.

- **Warehouse:** list ducks sorted by quantity, add (merging identical ducks), edit price and quantity, logical delete.
- **Store:** `POST /api/store/quotes` returns the package type, protection, an itemised price breakdown and the total.

Design documents: [HLD.md](HLD.md) (architecture), [DB-DESIGN.md](DB-DESIGN.md) (schema and MyBatis),
[DECISIONS.md](DECISIONS.md) (every ambiguity and how it was resolved).

---

## Run it (only Docker needed)

```bash
docker compose up --build
```

| What | URL |
|---|---|
| Warehouse UI | http://localhost:5173 |
| REST API | http://localhost:8080/api/ducks |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| Health | http://localhost:8080/actuator/health |
| MySQL | `localhost:3306`, database `duckstore`, user `duck` / password `duck` |

The first start loads six demo ducks (including two Red/Large ducks at different prices).
To start with an empty warehouse, remove `classpath:db/demo` from `FLYWAY_LOCATIONS` in
`docker-compose.yml` and run `docker compose down -v` to drop the old data.

Credentials can be overridden by copying `.env.example` to `.env`.

## Develop locally

Requirements: JDK 21, Node 22, Docker (for MySQL and the integration tests).

```bash
docker compose up -d db                      # MySQL only
./mvnw spring-boot:run                       # API on :8080   (Windows: mvnw.cmd spring-boot:run)
cd web && npm install && npm run dev         # UI on :5173, proxies /api to :8080
```

To load demo data in this mode, set `FLYWAY_LOCATIONS=classpath:db/migration/warehouse,classpath:db/demo`.

## Tests

```bash
./mvnw verify          # 53 unit + architecture tests, 24 integration tests on MySQL (Testcontainers; Docker must run)
./mvnw test            # unit + architecture tests only, no Docker needed
cd web && npm test     # 21 UI tests (Vitest + Testing Library)
```

What the tests prove:

| Area | Test | Proves |
|---|---|---|
| Pricing | `PricingPipelineTest` | Every rule, to the cent, with hand-computed totals; boundaries at 100/101 and 1000/1001 units; total always equals the sum of breakdown lines |
| Packaging | `PackagingPolicyTest` | All 15 size × shipping-mode combinations |
| Price lots | `LotAllocatorTest`, `QuoteServiceTest` | Orders fill from the cheapest stock first; short stock is reported |
| Merge rule under concurrency | `DuckMapperIT`, `DuckApiIT` | 50 parallel adds (and 40 parallel HTTP requests) of the same duck end as **one row with the summed quantity** |
| Warehouse rules | `DuckApiIT` | Merge vs create (200 vs 201), color/size not editable, stale edits rejected, logical delete, validation errors |
| Quote API | `QuoteApiIT` | Full quotes from real stock, 422 for short stock, 400 for invalid orders |
| Architecture | `ArchitectureTest` | Module boundaries: store only uses the warehouse's public API; the pricing domain has no framework code |

CI runs all of the above on every push (`.github/workflows/ci.yml`).

---

## API

All errors are `application/problem+json` (RFC 9457).

### Warehouse

| Method | Path | Result |
|---|---|---|
| GET | `/api/ducks?order=asc\|desc` | Active ducks sorted by quantity (default `asc`) |
| GET | `/api/ducks/{id}` | One duck, 404 if missing or deleted |
| POST | `/api/ducks` | **201** new duck, or **200** with `"merged": true` when added to an existing duck |
| PATCH | `/api/ducks/{id}` | Edit `price` and/or `quantity`; send the `version` you read. 409 if it changed meanwhile |
| DELETE | `/api/ducks/{id}` | 204; logical delete |

```bash
curl -X POST localhost:8080/api/ducks -H 'Content-Type: application/json' \
  -d '{"color":"Red","size":"XLarge","price":200,"quantity":10000}'

curl -X PATCH localhost:8080/api/ducks/1 -H 'Content-Type: application/json' \
  -d '{"price":199.99,"quantity":9000,"version":0}'
```

### Store

```bash
curl -X POST localhost:8080/api/store/quotes -H 'Content-Type: application/json' \
  -d '{"color":"Red","size":"Large","quantity":150,"country":"USA","shippingMode":"Air"}'
```

```json
{
  "color": "Red", "size": "Large", "quantity": 150, "destination": "US", "shippingMode": "Air",
  "packageType": "WOOD",
  "protection": ["POLYSTYRENE_BALLS"],
  "currency": "USD",
  "lots": [{ "unitPrice": 10.00, "quantity": 150, "cost": 1500.00 }],
  "breakdown": [
    { "code": "SUBTOTAL",        "description": "Ducks: 150 units",                  "amount": 1500.00 },
    { "code": "VOLUME_DISCOUNT", "description": "More than 100 units: 20% discount", "rate": -0.20, "base": 1500.00, "amount": -300.00 },
    { "code": "PACKAGE_WOOD",    "description": "Surcharge for wood package",        "rate": 0.05,  "base": 1200.00, "amount": 60.00 },
    { "code": "DESTINATION_US",  "description": "Destination US surcharge",          "rate": 0.18,  "base": 1260.00, "amount": 226.80 },
    { "code": "SHIPPING_AIR",    "description": "Air shipment, 30 USD x 150 units",  "amount": 4500.00 }
  ],
  "total": 5986.80
}
```

Request fields: `color`, `size`, `quantity` (1 to 1,000,000), `country` (name or code: "USA", "US",
"Bolivia", "India", or any other country), `shippingMode` (`Land`, `Air`, `Sea`). Labels are case-insensitive.

### How a price is calculated

Rules run in the order the exercise lists them, each percentage applying to the running total
(decision D1 in [DECISIONS.md](DECISIONS.md)):

1. **Subtotal** = quantity × unit price, filled from the cheapest stock first if a duck has several prices.
2. **Volume discount:** more than 100 units → −20%.
3. **Package:** wood +5%, plastic +10%, cardboard −1%.
4. **Destination:** USA +18%, Bolivia +13%, India +19%, other +15%.
5. **Shipping** (added last, not taxed): Sea +400 USD; Land +10 USD/unit; Air +30 USD/unit, reduced by 15% above 1000 units.

Each line is rounded half-up to the cent; the total is the sum of the lines.

---

## Project structure

```
src/main/java/com/duckstore/
  warehouse/  api/          public types for other modules: WarehouseQuery, Color, Size, StockLot
              domain/       Duck, SortDirection
              application/  DuckService (use cases), WarehouseQueryService
              persistence/  DuckMapper + LabeledEnumTypeHandler (MyBatis)
              web/          DuckController and request/response records
  store/      domain/       order (Order, Destination, LotAllocator), packaging, pricing — plain Java
              application/  QuoteService, wiring
              web/          QuoteController
  shared/     error/        exceptions and the problem+json handler
src/main/resources/
  mappers/DuckMapper.xml          all SQL
  db/migration/warehouse/         Flyway schema
  db/demo/                        demo data
web/                              React + Vite + TypeScript UI
```

## What I would do next at scale (not built)

- Real orders: reserve stock atomically (`UPDATE … SET quantity = quantity - ? WHERE quantity >= ?`) with idempotency keys.
- Pricing rates that change often: versioned configuration with effective dates; the pipeline stays as is.
- If the store needs to scale or ship independently: move it into its own service and give `WarehouseQuery` an HTTP adapter (HLD §14).
- Authentication, pagination of the duck list, tracing (OpenTelemetry).
