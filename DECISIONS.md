# Decisions

The exercise leaves several points open. Each decision below says what was chosen, what else was
considered, and why. Where code implements a decision, the class is named.

## Pricing

| ID | Question | Decision | Alternatives | Why |
|---|---|---|---|---|
| D1 | How do the percentage rules combine? | **Sequentially, in the listed order**, each percentage applied to the running total: volume discount → package → destination. (`PricingPipeline`) | Apply every percentage to the original subtotal | The rules say "the total cost", which changes as rules apply. One fixed order is easy to test and explain. For 150 Large ducks at 10.00 to the USA by air this gives **5,986.80**; the alternative would give 6,045.00 |
| D2 | Is shipping part of "the total cost" that percentages apply to? | **No.** Shipping charges are added after all percentages and are not discounted or taxed. (`ShippingChargeRule` runs last) | Tax shipping too | Rules 10–12 are flat amounts "to add", listed after the percentages; taxing a flat fee would make it no longer flat |
| D3 | Boundaries | "More than 100" means 101+; "exceeds 1000" means 1001+ | ≥ 100 / ≥ 1000 | Literal reading; tested at 100/101 and 1000/1001 |
| D4 | What does the air 15% reduction apply to? | Only the air charge (30 × units), shown as its own breakdown line | The whole total | The rule says "reduce the air charge" |
| D5 | Rounding | Every breakdown line is rounded half-up to the cent; the total is the sum of the rounded lines | Round only the final total | The breakdown must add up exactly to the total the customer sees |
| D6 | Money types | `DECIMAL(10,2)` in MySQL, `BigDecimal` in Java (built from strings), exact decimal numbers in JSON | `double`, as the brief's table says | "To the cent" correctness; a double cannot represent most cent values exactly |

## Store order handling

| ID | Question | Decision | Alternatives | Why |
|---|---|---|---|---|
| D7 | The order has no price, and one color + size can have several prices. Which price? | **Fill the order from the cheapest active stock first**, pricing each lot at its own price (`LotAllocator`). The response lists the lots used | Reject as ambiguous; always use the cheapest price; use the highest; average | Uses real warehouse data, deterministic, and matches how stock would actually be picked |
| D8 | What if there isn't enough stock? | **422** with `requested` and `available` | Quote anyway | A price for ducks that don't exist is misleading |
| D9 | Does a quote reserve or remove stock? | **No.** The endpoint is read-only | Decrement stock | The brief calls it an "order-pricing API"; reservation is a separate feature (README "next steps") |
| D10 | Country input | Names or codes, case-insensitive: "USA", "US", "United States" → US; same for Bolivia (BO) and India (IN). Anything else is "other" (+15%) (`Destination`) | Require ISO codes only | Friendly for API users, while the rules match reliably |
| D11 | Value format | Color, size and shipping mode accept the brief's labels in any case ("red", "Red"); responses use the brief's labels | Uppercase enum names | Matches the brief's vocabulary |

## Warehouse

| ID | Question | Decision | Alternatives | Why |
|---|---|---|---|---|
| D12 | How is the merge rule kept under concurrent adds? | **The database enforces it**: a unique key on (color, size, price, active flag) and one atomic `INSERT … ON DUPLICATE KEY UPDATE` | Java lock; `SELECT … FOR UPDATE` then insert | Correct across threads and across several app instances; one statement, no race window. Proven by a 50-thread test |
| D13 | Do deleted ducks take part in merging? | **No.** Adding a duck identical to a deleted one creates a new record | Revive the deleted record | Deleted means gone; reviving would silently bring back an old id. A generated column (`active_key`) excludes deleted rows from the unique key |
| D14 | Edit changes the price to one that another active duck of the same color and size already has | **409 Conflict** with an explanation | Merge the two ducks automatically | Keeps the invariant without surprising side effects; the user can adjust the other duck's quantity |
| D15 | Two people edit the same duck | **Optimistic locking**: the client sends the `version` it read; a stale edit gets 409 | Last write wins | A silent overwrite could lose stock that was just added |
| D16 | Add response | 201 + `Location` for a new duck; **200 with `merged: true`** when stock was added to an existing duck | Always 201 | The client can tell the user what happened |
| D17 | Can quantity be 0? | Adding requires at least 1 unit; editing allows 0 (sold out, still listed) | Disallow 0 everywhere | Adding nothing is meaningless; an empty bin is a real state |
| D18 | Price and quantity limits | Price > 0, at most 2 decimals, up to 99,999,999.99; quantity up to 1,000,000 per request | No limits | Catches typos and keeps stock inside the column type |
| D19 | Sort | By quantity, ascending by default, toggle to descending; ties by id | Fixed direction | The brief says "sort by quantity" without a direction |
| D20 | Deleting twice | Idempotent: 204 again. An id that never existed is 404 | 404 the second time | Safe to retry |

## Architecture

| ID | Question | Decision | Alternatives | Why |
|---|---|---|---|---|
| D21 | Architecture style | **Modular monolith**: one Spring Boot app with `warehouse` and `store` modules. The store sees the warehouse only through the `WarehouseQuery` interface; ArchUnit tests enforce this | Microservices (warehouse service, store service, gateway) | Two small modules with no need to scale or deploy separately; the brief penalises overengineering. The boundary is ready for a split (HLD §14) |
| D22 | Persistence | **MyBatis** with SQL in `DuckMapper.xml` | Spring Data JPA | The important statements (upsert, versioned update, soft delete) are MySQL-specific SQL either way; explicit SQL is easier to review under concurrency |
| D23 | Database | MySQL 8 | MongoDB | DECIMAL, ENUM, generated columns and unique keys express the rules directly |
| D24 | Patterns | Packaging: lookup table + Strategy per shipping mode. Pricing: Chain of Responsibility (ordered `PricingRule`s) + Strategy per shipping charge | Rule engine; database-configured rules | Small, testable, and a new rule is one class. Anything more would exceed the brief |
| D25 | Scope | No store UI, no authentication | Build them | The brief asks for depth over breadth |
