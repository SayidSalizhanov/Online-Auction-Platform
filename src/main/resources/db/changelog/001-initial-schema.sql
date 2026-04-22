--liquibase formatted sql

--changeset auction:1
CREATE TABLE users (
    id         BIGSERIAL PRIMARY KEY,
    username   VARCHAR(50)  UNIQUE NOT NULL,
    email      VARCHAR(100) UNIQUE NOT NULL,
    password   VARCHAR(255) NOT NULL,
    role       VARCHAR(20)  NOT NULL,
    created_at TIMESTAMP DEFAULT NOW()
);

--changeset auction:2
CREATE TABLE categories (
    id        BIGSERIAL PRIMARY KEY,
    name      VARCHAR(100) NOT NULL,
    parent_id BIGINT REFERENCES categories(id)
);

--changeset auction:3
CREATE TABLE lots (
    id            BIGSERIAL PRIMARY KEY,
    seller_id     BIGINT         NOT NULL REFERENCES users(id),
    title         VARCHAR(200)   NOT NULL,
    description   TEXT,
    category_id   BIGINT REFERENCES categories(id),
    status        VARCHAR(20)    NOT NULL DEFAULT 'DRAFT',
    start_price   NUMERIC(19, 2) NOT NULL,
    current_price NUMERIC(19, 2) NOT NULL,
    min_bid_step  NUMERIC(19, 2) NOT NULL DEFAULT 1.00,
    start_at      TIMESTAMP,
    end_at        TIMESTAMP      NOT NULL,
    winner_id     BIGINT REFERENCES users(id),
    winner_price  NUMERIC(19, 2),
    created_at    TIMESTAMP DEFAULT NOW(),
    version       BIGINT    DEFAULT 0
);

CREATE INDEX idx_lots_status ON lots(status);
CREATE INDEX idx_lots_end_at ON lots(end_at);

--changeset auction:4
CREATE TABLE bids (
    id         BIGSERIAL PRIMARY KEY,
    lot_id     BIGINT         NOT NULL REFERENCES lots(id),
    bidder_id  BIGINT         NOT NULL REFERENCES users(id),
    amount     NUMERIC(19, 2) NOT NULL,
    placed_at  TIMESTAMP DEFAULT NOW(),
    is_winning BOOLEAN   DEFAULT FALSE
);

CREATE INDEX idx_bids_lot_id ON bids(lot_id);
CREATE INDEX idx_bids_bidder_id ON bids(bidder_id);

--changeset auction:5
CREATE TABLE auction_results (
    id          BIGSERIAL PRIMARY KEY,
    lot_id      BIGINT UNIQUE NOT NULL REFERENCES lots(id),
    winner_id   BIGINT REFERENCES users(id),
    final_price NUMERIC(19, 2),
    total_bids  INT       DEFAULT 0,
    created_at  TIMESTAMP DEFAULT NOW()
);
