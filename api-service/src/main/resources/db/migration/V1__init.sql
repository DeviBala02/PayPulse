CREATE TABLE users (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  username      VARCHAR(50)  NOT NULL UNIQUE,
  password_hash VARCHAR(100) NOT NULL,
  created_at    TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
);

CREATE TABLE user_roles (
  user_id BIGINT      NOT NULL,
  role    VARCHAR(30) NOT NULL,
  PRIMARY KEY (user_id, role),
  CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE accounts (
  id             BIGINT AUTO_INCREMENT PRIMARY KEY,
  account_number VARCHAR(30)    NOT NULL UNIQUE,
  owner_username VARCHAR(50)    NOT NULL,
  balance        DECIMAL(19, 2) NOT NULL,
  version        BIGINT         NOT NULL DEFAULT 0,
  created_at     TIMESTAMP(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
);

CREATE TABLE transactions (
  id              BIGINT AUTO_INCREMENT PRIMARY KEY,
  txn_id          VARCHAR(40)    NOT NULL UNIQUE,
  idempotency_key VARCHAR(100)   NOT NULL,
  created_by      VARCHAR(50)    NOT NULL,
  from_account    VARCHAR(30)    NOT NULL,
  to_account      VARCHAR(30)    NOT NULL,
  amount          DECIMAL(19, 2) NOT NULL,
  status          VARCHAR(20)    NOT NULL,
  failure_mode    VARCHAR(20)    NOT NULL,
  failure_reason  VARCHAR(255),
  version         BIGINT         NOT NULL DEFAULT 0,
  created_at      TIMESTAMP(6)   NOT NULL,
  updated_at      TIMESTAMP(6)   NOT NULL,
  -- Safety net behind the Redis idempotency check: the DB itself refuses duplicates.
  CONSTRAINT uk_txn_user_idem UNIQUE (created_by, idempotency_key),
  INDEX idx_txn_status_updated (status, updated_at),
  INDEX idx_txn_created (created_at)
);

-- Immutable double-entry ledger: rows are only ever inserted, never updated or deleted.
CREATE TABLE ledger_entries (
  id             BIGINT AUTO_INCREMENT PRIMARY KEY,
  txn_id         VARCHAR(40)    NOT NULL,
  account_number VARCHAR(30)    NOT NULL,
  direction      VARCHAR(10)    NOT NULL,
  amount         DECIMAL(19, 2) NOT NULL,
  created_at     TIMESTAMP(6)   NOT NULL,
  INDEX idx_ledger_txn (txn_id)
);

-- Transactional outbox: events are saved in the SAME DB transaction as the business change,
-- then a background publisher sends them to Kafka.
CREATE TABLE outbox_events (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  event_id     VARCHAR(40)  NOT NULL UNIQUE,
  aggregate_id VARCHAR(40)  NOT NULL,
  topic        VARCHAR(100) NOT NULL,
  payload      TEXT         NOT NULL,
  published    BOOLEAN      NOT NULL DEFAULT FALSE,
  created_at   TIMESTAMP(6) NOT NULL,
  INDEX idx_outbox_pending (published, id)
);
