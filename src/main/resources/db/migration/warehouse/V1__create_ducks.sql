-- Warehouse module: ducks table.
-- The merge rule (one active duck per color + size + price) is enforced here by
-- uq_ducks_active. active_key is NULL for deleted rows, and NULLs never collide in a
-- unique index, so deleted ducks are excluded (MySQL has no partial unique index).
CREATE TABLE ducks (
  id          INT UNSIGNED      NOT NULL AUTO_INCREMENT,
  color       ENUM('Red','Green','Yellow','Black')             NOT NULL,
  size        ENUM('XLarge','Large','Medium','Small','XSmall') NOT NULL,
  price       DECIMAL(10,2)     NOT NULL,
  quantity    INT UNSIGNED      NOT NULL DEFAULT 0,
  deleted     BOOLEAN           NOT NULL DEFAULT FALSE,
  version     INT UNSIGNED      NOT NULL DEFAULT 0,
  active_key  TINYINT GENERATED ALWAYS AS (IF(deleted, NULL, 1)) STORED,
  created_at  DATETIME(3)       NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at  DATETIME(3)       NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                                ON UPDATE CURRENT_TIMESTAMP(3),

  PRIMARY KEY (id),
  CONSTRAINT uq_ducks_active UNIQUE (color, size, price, active_key),
  CONSTRAINT ck_ducks_price  CHECK (price > 0),
  KEY ix_ducks_list (deleted, quantity, id),
  KEY ix_ducks_lots (color, size, deleted, price)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
