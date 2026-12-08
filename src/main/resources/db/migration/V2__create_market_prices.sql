CREATE TABLE market_prices (
                               id          BIGSERIAL    PRIMARY KEY,
                               crop        VARCHAR(100) NOT NULL,
                               market      VARCHAR(150) NOT NULL,
                               price_kes   INTEGER      NOT NULL,        -- KES per 90kg bag
                               updated_at  TIMESTAMP    DEFAULT NOW(),

                               CONSTRAINT chk_price_positive CHECK (price_kes > 0)
);

-- The query does:
--   WHERE LOWER(crop) = LOWER(?) AND LOWER(market) = LOWER(?)
--   ORDER BY updated_at DESC LIMIT 1
-- So this composite index covers the lookup exactly.
CREATE INDEX idx_market_prices_crop_market
    ON market_prices (LOWER(crop), LOWER(market));

-- Speeds up the ORDER BY updated_at on the filtered result
CREATE INDEX idx_market_prices_updated
    ON market_prices (updated_at DESC);