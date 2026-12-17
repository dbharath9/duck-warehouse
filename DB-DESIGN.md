# Duck Store: MySQL Schema and MyBatis Persistence Design

| | |
|---|---|
| Version | 0.1 (draft) |
| Date | 2026-12-15 |
| Owner | `warehouse` module of the Duck Store app (the only module with tables or SQL) |
| Stack | MySQL 8.0.20+ · MyBatis 3 via `mybatis-spring-boot-starter` 3.x · Flyway · Java 21 |
| Related | `HLD.md` §9 |

---

> The code in `src/` is the source of truth. Snippets below are excerpts; `Color`, `Size` and `StockLot` live in `com.duckstore.warehouse.api` because the store module uses them too.

## 1. Design summary

- One business table, `ducks`, in schema `duckstore`. Flyway adds its own `flyway_schema_history` table.
- The **merge rule is enforced by the database**: a unique key over `(color, size, price, active_key)`, where `active_key` is a generated column that is `NULL` for deleted rows. Add-duck is one atomic `INSERT … ON DUPLICATE KEY UPDATE`.
- **MyBatis** is used instead of JPA. Every statement is explicit SQL in mapper XML, which suits this design: the key statements (upsert, versioned update, soft delete) are MySQL-specific and would be native queries under JPA anyway.
- Optimistic locking is hand-written (`version` column in the `WHERE` clause), because MyBatis has no `@Version`.
- The `store` module has no tables and no SQL; it reads lots in-process through the warehouse module's public `WarehouseQuery` interface, which calls `DuckMapper.findActiveLots`.

### Why MyBatis here (for DECISIONS.md)

| Option | For | Against |
|---|---|---|
| **MyBatis (chosen)** | SQL is visible and reviewable; MySQL features (generated column, upsert, `ROW_COUNT` semantics) used directly; no hidden flushes or dirty checking; easy to explain in an interview | More boilerplate for plain CRUD; optimistic locking written by hand |
| Spring Data JPA | Less code for CRUD; `@Version` built in | The critical statements still need native SQL; generated columns and upsert fight the entity model; harder to reason about under concurrency |
| Spring JDBC (`JdbcClient`) | Very light | Manual row mapping; no XML separation of SQL |

---

## 2. Entity-relationship view

```mermaid
erDiagram
    DUCKS {
        int id PK "AUTO_INCREMENT"
        enum color "Red | Green | Yellow | Black"
        enum size "XLarge | Large | Medium | Small | XSmall"
        decimal price "DECIMAL(10,2) > 0"
        int quantity ">= 0"
        boolean deleted "logical delete flag"
        int version "optimistic lock counter"
        tinyint active_key "GENERATED: IF(deleted, NULL, 1)"
        datetime created_at "UTC, ms precision"
        datetime updated_at "UTC, ms precision"
    }
```

A single table is enough for the brief. An optional stock-movement audit table is described in §9 but is **not** planned for the submission.

---

## 3. DDL (Flyway migration `db/migration/warehouse/V1__create_ducks.sql`)

```sql
CREATE TABLE ducks (
  id          INT UNSIGNED      NOT NULL AUTO_INCREMENT,
  color       ENUM('Red','Green','Yellow','Black')                NOT NULL,
  size        ENUM('XLarge','Large','Medium','Small','XSmall')    NOT NULL,
  price       DECIMAL(10,2)     NOT NULL,
  quantity    INT UNSIGNED      NOT NULL DEFAULT 0,
  deleted     BOOLEAN           NOT NULL DEFAULT FALSE,
  version     INT UNSIGNED      NOT NULL DEFAULT 0,
  active_key  TINYINT GENERATED ALWAYS AS (IF(deleted, NULL, 1)) STORED,
  created_at  DATETIME(3)       NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at  DATETIME(3)       NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                                ON UPDATE CURRENT_TIMESTAMP(3),

  PRIMARY KEY (id),
  CONSTRAINT uq_ducks_active   UNIQUE (color, size, price, active_key),
  CONSTRAINT ck_ducks_price    CHECK (price > 0),
  KEY ix_ducks_list  (deleted, quantity, id),
  KEY ix_ducks_lots  (color, size, deleted, price)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
```

### Column decisions

| Column | Type | Why |
|---|---|---|
| `id` | `INT UNSIGNED AUTO_INCREMENT` | Brief says "Integer, stable identifier". Never reused because rows are only soft-deleted |
| `color`, `size` | `ENUM` with the brief's exact labels | DB rejects invalid values; 1 byte each; values read as the brief writes them |
| `price` | `DECIMAL(10,2)` | Exact cents. The brief's "Double" is deliberately not used (decision recorded). Exact type also makes the unique key reliable: 10.0 and 10.00 are the same value |
| `quantity` | `INT UNSIGNED` | Stock can't go negative; an UNSIGNED overflow on merge raises an error instead of wrapping |
| `deleted` | `BOOLEAN` | Logical delete as required |
| `version` | `INT UNSIGNED` | Optimistic locking for edits; also bumped by merge and delete so any change invalidates a stale edit |
| `active_key` | generated `TINYINT`, `STORED` | `1` for active rows, `NULL` for deleted. Unique indexes allow many NULLs, so only active ducks are unique. This emulates a partial unique index, which MySQL lacks. `STORED` keeps the value materialised in the row and the index, so uniqueness checks and locking behave like an ordinary column |
| `created_at`, `updated_at` | `DATETIME(3)` | Audit/debug; the server runs in UTC (`serverTimezone=UTC` in the JDBC URL) |

### Index decisions

| Index | Serves | Notes |
|---|---|---|
| `PRIMARY (id)` | Get/edit/delete by id | |
| `uq_ducks_active (color, size, price, active_key)` | **Merge invariant** and the upsert's conflict target | Also covers "find active duck by color+size+price" |
| `ix_ducks_list (deleted, quantity, id)` | `GET /api/ducks` sorted by quantity | Filter on `deleted = 0`, then ordered by quantity with id as tie-breaker; no filesort |
| `ix_ducks_lots (color, size, deleted, price)` | Internal lot lookup for quotes, cheapest first | Equality on the first three columns, ordered by price |

### Seed data (`V2__seed_demo_ducks.sql`, run only with the `demo` Flyway location)

```sql
INSERT INTO ducks (color, size, price, quantity) VALUES
  ('Red',    'XLarge', 200.00, 10000),
  ('Red',    'Large',   10.00,   400),
  ('Red',    'Large',   12.50,   900),
  ('Green',  'Medium',   8.75,   150),
  ('Yellow', 'Small',    3.20,  2500),
  ('Black',  'XSmall',   2.10,    50);
```
Two Red/Large rows at different prices exist on purpose, to demonstrate cheapest-first lot allocation.

---

## 4. Java mapping

### 4.1 Domain row and enums

```java
public enum Color { RED("Red"), GREEN("Green"), YELLOW("Yellow"), BLACK("Black");
    private final String label; /* ctor + getter + fromLabel(String) */ }

public enum Size  { XLARGE("XLarge"), LARGE("Large"), MEDIUM("Medium"), SMALL("Small"), XSMALL("XSmall");
    private final String label; /* ctor + getter + fromLabel(String) */ }

public record Duck(Integer id, Color color, Size size, BigDecimal price,
                   int quantity, boolean deleted, int version,
                   LocalDateTime createdAt, LocalDateTime updatedAt) {}   // UTC

public record StockLot(BigDecimal price, int quantity) {}   // in warehouse.api
```

### 4.2 Enum type handler

Java uses idiomatic constants (`XLARGE`) while the DB stores the brief's labels (`XLarge`). One generic handler maps between them:

```java
@MappedTypes({Color.class, Size.class})
public class LabeledEnumTypeHandler<E extends Enum<E> & Labeled> extends BaseTypeHandler<E> {
    // setNonNullParameter -> ps.setString(i, e.label())
    // getNullableResult   -> E.fromLabel(rs.getString(col))
}
```
Registered via `mybatis.type-handlers-package`. `BigDecimal` ↔ `DECIMAL` and `LocalDateTime` ↔ `DATETIME` use MyBatis's built-in handlers (UTC via `serverTimezone=UTC`).

### 4.3 Configuration (`application.yml` excerpt)

```yaml
spring:
  datasource:
    url: jdbc:mysql://db:3306/duckstore?serverTimezone=UTC&useAffectedRows=true
    username: ${DB_USER}
    password: ${DB_PASSWORD}
  flyway:
    locations: classpath:db/migration/warehouse   # add classpath:db/demo for seed data
mybatis:
  mapper-locations: classpath:mappers/*.xml
  type-handlers-package: com.duckstore.warehouse.persistence.typehandler
  configuration:
    map-underscore-to-camel-case: true
    default-statement-timeout: 5
```

`useAffectedRows=true` makes MySQL return **1 for an insert and 2 for an update** from `INSERT … ON DUPLICATE KEY UPDATE`. That is how `DuckService` knows whether it created a duck (201) or merged one (200).

---

## 5. Mapper interface

```java
@Mapper
public interface DuckMapper {

    /** Atomic add-or-merge. Returns 1 if inserted, 2 if merged. Fills cmd.id either way. */
    int upsertAdd(AddDuckCommand cmd);

    Optional<Duck> findActiveById(@Param("id") int id);

    Optional<Duck> findById(@Param("id") int id);             // includes deleted, for 404 vs 409 decisions

    List<Duck> findActive(@Param("direction") SortDirection direction);

    /** Versioned update of price/quantity. Returns rows updated (0 or 1). */
    int updatePriceAndQuantity(@Param("id") int id,
                               @Param("price") BigDecimal price,
                               @Param("quantity") int quantity,
                               @Param("expectedVersion") int expectedVersion);

    /** Soft delete. Returns rows updated (0 if already deleted or missing). */
    int softDelete(@Param("id") int id);

    /** Active lots for a quote, cheapest first, only with stock. */
    List<StockLot> findActiveLots(@Param("color") Color color, @Param("size") Size size);
}
```

`AddDuckCommand` is a small mutable class (not a record) so MyBatis can write the generated `id` back into it.

---

## 6. Mapper XML (`mappers/DuckMapper.xml`)

```xml
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE mapper PUBLIC "-//mybatis.org//DTD Mapper 3.0//EN"
  "https://mybatis.org/dtd/mybatis-3-mapper.dtd">
<mapper namespace="com.duckstore.warehouse.persistence.DuckMapper">

  <sql id="duckColumns">
    id, color, size, price, quantity, deleted, version, created_at, updated_at
  </sql>

  <resultMap id="duckMap" type="com.duckstore.warehouse.domain.Duck">
    <constructor>
      <idArg  column="id"         javaType="java.lang.Integer"/>
      <arg    column="color"      javaType="com.duckstore.warehouse.api.Color"/>
      <arg    column="size"       javaType="com.duckstore.warehouse.api.Size"/>
      <arg    column="price"      javaType="java.math.BigDecimal"/>
      <arg    column="quantity"   javaType="_int"/>
      <arg    column="deleted"    javaType="_boolean"/>
      <arg    column="version"    javaType="_int"/>
      <arg    column="created_at" javaType="java.time.LocalDateTime"/>
      <arg    column="updated_at" javaType="java.time.LocalDateTime"/>
    </constructor>
  </resultMap>

  <!-- 1. Add-or-merge: one atomic statement; the unique key decides.
       id = LAST_INSERT_ID(id) makes the merged row's id come back via useGeneratedKeys.
       The row alias (AS incoming) replaces VALUES(), which is deprecated since MySQL 8.0.20. -->
  <insert id="upsertAdd" useGeneratedKeys="true" keyProperty="id" keyColumn="id">
    INSERT INTO ducks (color, size, price, quantity)
    VALUES (#{color}, #{size}, #{price}, #{quantity}) AS incoming
    ON DUPLICATE KEY UPDATE
      quantity = ducks.quantity + incoming.quantity,
      version  = ducks.version + 1,
      id       = LAST_INSERT_ID(ducks.id)
  </insert>

  <select id="findActiveById" resultMap="duckMap">
    SELECT <include refid="duckColumns"/> FROM ducks
    WHERE id = #{id} AND deleted = FALSE
  </select>

  <select id="findById" resultMap="duckMap">
    SELECT <include refid="duckColumns"/> FROM ducks WHERE id = #{id}
  </select>

  <!-- 2. Listing: direction is an enum and chosen with <choose>, never ${} string-substituted -->
  <select id="findActive" resultMap="duckMap">
    SELECT <include refid="duckColumns"/> FROM ducks
    WHERE deleted = FALSE
    <choose>
      <when test="direction == @com.duckstore.warehouse.domain.SortDirection@DESC">ORDER BY quantity DESC, id DESC</when>
      <otherwise>ORDER BY quantity ASC, id ASC</otherwise>
    </choose>
  </select>

  <!-- 3. Edit with optimistic locking: succeeds only if nobody changed the row since it was read -->
  <update id="updatePriceAndQuantity">
    UPDATE ducks
    SET price = #{price}, quantity = #{quantity}, version = version + 1
    WHERE id = #{id} AND version = #{expectedVersion} AND deleted = FALSE
  </update>

  <!-- 4. Logical delete; bumps version so an in-flight edit of this duck fails -->
  <update id="softDelete">
    UPDATE ducks SET deleted = TRUE, version = version + 1
    WHERE id = #{id} AND deleted = FALSE
  </update>

  <!-- 5. Lots for quoting: one row per active price (guaranteed by the unique key) -->
  <select id="findActiveLots" resultMap="lotMap">   <!-- lotMap: constructor mapping to the StockLot record -->
    SELECT price, quantity FROM ducks
    WHERE color = #{color} AND size = #{size} AND deleted = FALSE AND quantity > 0
    ORDER BY price ASC
  </select>

</mapper>
```

---

## 7. How `DuckService` uses the mapper (result → HTTP)

| Use case | Mapper call | Outcome mapping |
|---|---|---|
| Add duck | `upsertAdd` | returns 1 → **201** created; 2 → **200** `merged: true`; then `findActiveById(cmd.id)` for the body |
| List | `findActive(direction)` | **200** |
| Get | `findActiveById` | empty → **404** |
| Edit | `updatePriceAndQuantity` | 1 → **200**. 0 → `findById`: missing or deleted → **404**; else version differs → **409 stale**. `DuplicateKeyException` (new price collides with another active duck) → **409 duplicate** |
| Delete | `softDelete` | 1 → **204**. 0 → `findById`: exists (already deleted) → **204** idempotent; missing → **404** |
| Lots (via `WarehouseQuery`) | `findActiveLots` | List, possibly empty; the store module turns empty/short stock into **422** |

Transactions: each use case is a single write statement, so `@Transactional` is only needed on edit (update + follow-up read for the error case) and on add (upsert + read-back), with isolation `READ_COMMITTED`.

---

## 8. Concurrency analysis

| Scenario | What happens | Why it's correct |
|---|---|---|
| Two adds of the same new duck at once | Both run the upsert. InnoDB takes a lock on the unique-index entry; the second statement waits, then sees the duplicate and runs the `UPDATE` branch | One row; quantity = sum. No app lock; works across app replicas |
| Add (merge) and edit of the same duck at once | Merge bumps `version`; the edit's `WHERE version = ?` then matches 0 rows | Edit gets **409 stale** instead of silently overwriting the added stock |
| Edit and delete at once | Delete bumps `version` and sets `deleted`; the edit matches 0 rows | Edit gets **404** (deleted) |
| Edit price to equal another active duck | Unique key rejects the update | **409 duplicate**; invariant holds |
| Add after a delete | Deleted row has `active_key = NULL`, so no conflict | A new row is created, as decided |
| Deadlocks under heavy parallel upserts | Rare with a single-row unique key, but possible | Service retries the upsert once on `DeadlockLoserDataAccessException`. That is safe because a deadlock victim's statement is rolled back, so the retry cannot double-count |

**Proof by test:** a Testcontainers integration test fires 50 concurrent `upsertAdd` calls (`ExecutorService` + `CountDownLatch` start gate) for one duck and asserts exactly one active row whose quantity equals the sum. A second test races edits against merges and asserts every edit either succeeds or gets 409, and no stock is lost.

---

## 9. Optional extension (not in the submission)

A `duck_stock_movements` table (`id, duck_id FK, delta, reason ENUM('ADD','MERGE','EDIT','DELETE'), created_at`) written in the same transaction would give a full audit trail and make stock reservations auditable later. It is left out because the brief does not ask for it and it penalises scope beyond the ask. Mention it as a next step only.

---

## 10. Testing the persistence layer

| Test | Setup | Asserts |
|---|---|---|
| Mapper tests (`@MybatisTest` + Testcontainers MySQL, Flyway applied) | Real MySQL 8 | Each statement's SQL and row counts; enum labels round-trip; DECIMAL precision kept |
| Merge rule | Same | Insert then upsert same key → 1 row, summed quantity, return values 1 then 2 |
| Soft delete + re-add | Same | Deleted row stays; re-add creates a new id; list hides deleted |
| Optimistic lock | Same | Update with stale version → 0 rows |
| Concurrency | `@SpringBootTest` + 50 threads | As in §8 |
| Constraint checks | Same | `price = 0` and negative quantity rejected by the DB even if validation were bypassed. Note: MySQL error 3819 (check constraint) reaches Spring as `UncategorizedSQLException`, not `DataIntegrityViolationException`, so API validation must catch bad prices first |

## 11. Generated files (in the project folder)

| File | Purpose |
|---|---|
| `src/main/resources/db/migration/warehouse/V1__create_ducks.sql` | Table, unique key, check, indexes |
| `src/main/resources/db/demo/V2__seed_demo_ducks.sql` | Demo data (opt-in Flyway location) |
| `src/main/resources/mappers/DuckMapper.xml` | All SQL statements |
| `src/main/resources/application.yml` | Datasource (`useAffectedRows=true`), Flyway, MyBatis settings |
| `src/main/java/com/duckstore/warehouse/api/*` and `domain/*` | `Color`, `Size`, `Labeled`, `StockLot`, `WarehouseQuery`; `Duck`, `SortDirection` |
| `src/main/java/com/duckstore/warehouse/persistence/DuckMapper.java` | Mapper interface |
| `src/main/java/com/duckstore/warehouse/persistence/AddDuckCommand.java` | Upsert parameter (receives the id) |
| `src/main/java/com/duckstore/warehouse/persistence/typehandler/LabeledEnumTypeHandler.java` | Enum ↔ label mapping |
| `src/test/java/com/duckstore/warehouse/persistence/DuckMapperIT.java` | 10 Testcontainers tests incl. 50-thread merge race |

Dependencies are in `pom.xml` (Spring Boot 4.1, `mybatis-spring-boot-starter` 4.1.0, Flyway, MySQL Connector/J, Testcontainers 2). Verified against MySQL 8.4.
