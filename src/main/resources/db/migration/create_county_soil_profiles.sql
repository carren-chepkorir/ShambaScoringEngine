CREATE TABLE county_soil_profiles (
                                      id               BIGSERIAL PRIMARY KEY,
                                      county           VARCHAR(100) NOT NULL UNIQUE,
                                      typical_ph_min   DECIMAL(4,2) NOT NULL,
                                      typical_ph_max   DECIMAL(4,2) NOT NULL,
                                      nitrogen_level   VARCHAR(20)  NOT NULL,   -- VERY_LOW | LOW | MEDIUM | HIGH
                                      phosphorus_level VARCHAR(20)  NOT NULL,
                                      acidity_risk     VARCHAR(20)  NOT NULL,   -- HIGH | MODERATE | LOW
                                      recommendation   TEXT         NOT NULL,
                                      updated_at       TIMESTAMP    DEFAULT NOW(),

                                      CONSTRAINT chk_ph_range     CHECK (typical_ph_min < typical_ph_max),
                                      CONSTRAINT chk_acidity_risk CHECK (acidity_risk IN ('HIGH','MODERATE','LOW')),
                                      CONSTRAINT chk_nitrogen     CHECK (nitrogen_level IN ('VERY_LOW','LOW','MEDIUM','HIGH'))
);

CREATE INDEX idx_county_lower ON county_soil_profiles (LOWER(county));