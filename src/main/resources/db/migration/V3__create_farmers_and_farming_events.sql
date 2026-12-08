-- Farmers and their recorded farming / loan events.
-- LoanHistoryTool reads LOAN_REPAID and LOAN_DEFAULTED events from farming_events,
-- joined to farmers by phone_number.

CREATE TABLE farmers (
    id            BIGSERIAL    PRIMARY KEY,
    phone_number  VARCHAR(20)  NOT NULL UNIQUE,   -- +254XXXXXXXXX
    full_name     VARCHAR(150),
    county        VARCHAR(100),
    created_at    TIMESTAMP    DEFAULT NOW()
);

CREATE TABLE farming_events (
    id           BIGSERIAL    PRIMARY KEY,
    farmer_id    BIGINT       NOT NULL REFERENCES farmers (id) ON DELETE CASCADE,
    event_type   VARCHAR(50)  NOT NULL,           -- e.g. LOAN_REPAID, LOAN_DEFAULTED, PLANTING, HARVEST
    event_data   JSONB        NOT NULL DEFAULT '{}'::jsonb,  -- e.g. {"amount_kes": 10000, "reason": "..."}
    recorded_at  TIMESTAMP    NOT NULL DEFAULT NOW()
);

-- LoanHistoryTool filters by farmer and event type, ordered by recorded_at
CREATE INDEX idx_farming_events_farmer_type_time
    ON farming_events (farmer_id, event_type, recorded_at DESC);
