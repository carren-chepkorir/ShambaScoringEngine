-- Typical harvest per acre for a crop in a county. Used to judge farming
-- performance fairly: a farmer's yield is compared per acre, so small farms
-- are not penalised for being small.

CREATE TABLE county_yield_benchmarks (
    id                 BIGSERIAL     PRIMARY KEY,
    county             VARCHAR(100)  NOT NULL,
    crop               VARCHAR(100)  NOT NULL,
    avg_bags_per_acre  DECIMAL(6,1)  NOT NULL,   -- 90kg bags per acre per season
    source             VARCHAR(255)  NOT NULL,
    updated_at         TIMESTAMP     DEFAULT NOW(),

    CONSTRAINT chk_bags_positive CHECK (avg_bags_per_acre > 0)
);

CREATE UNIQUE INDEX idx_yield_benchmark_county_crop
    ON county_yield_benchmarks (LOWER(county), LOWER(crop));
