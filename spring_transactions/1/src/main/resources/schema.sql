-- Spring Boot runs this file by itself at startup, because the database is in memory.
-- A real project uses Flyway or Liquibase for this.

-- Lessons 1 and 2: wallet to wallet transfer
CREATE TABLE wallet (
    id      VARCHAR(20) PRIMARY KEY,
    balance BIGINT NOT NULL
);

CREATE TABLE audit_log (
    id      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    message VARCHAR(100) NOT NULL
);

CREATE TABLE cashback (
    id        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    wallet_id VARCHAR(20) NOT NULL,
    amount    BIGINT NOT NULL
);

-- Lesson 3: flash sale, one phone left
CREATE TABLE product (
    id      VARCHAR(20) PRIMARY KEY,
    price   BIGINT NOT NULL,
    stock   BIGINT NOT NULL,
    version BIGINT NOT NULL
);

CREATE TABLE sale (
    id       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    customer VARCHAR(20) NOT NULL
);

-- Lesson 4: order, payment, outbox
CREATE TABLE orders (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    request_key VARCHAR(40) NOT NULL UNIQUE,   -- the idempotency key: a second click cannot insert a second row
    product_id  VARCHAR(20) NOT NULL,
    amount      BIGINT NOT NULL,
    status      VARCHAR(20) NOT NULL
);

CREATE TABLE outbox (
    id      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    message VARCHAR(100) NOT NULL,
    sent    BOOLEAN DEFAULT FALSE NOT NULL
);
